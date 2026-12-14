package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GameItemStack
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.inventory.GuiChest
import net.minecraft.client.resources.I18n
import net.minecraft.init.Blocks
import net.minecraft.inventory.ContainerChest
import net.minecraft.inventory.InventoryEnderChest
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.util.MovingObjectPosition

/** Game-thread-only, session-local observations. No server inventory is queried or mutated. */
internal object Minecraft189EnderChestTracker {
	private val state = EnderChestSession<ItemStack> { it.copy() }

	fun tick() {
		val minecraft = Minecraft.getMinecraft()
		val player = minecraft.thePlayer
		val world = minecraft.theWorld
		val connection = minecraft.netHandler
		state.retainSession(world, player, connection)
		if (world == null || player == null || connection == null) return

		val window =
			if (minecraft.currentScreen is GuiChest) {
				(player.openContainer as? ContainerChest)?.let(::window)
			} else null

		// S2D flattens the translated title into InventoryBasic, even in single-player. It
		// carries no Ender Chest type or block position. Never trust that title by itself.
		if (minecraft.currentScreen != null && window == null) state.useTarget(false)
		state.observe(null, window)
	}

	/** GuiContainer.onGuiClosed HEAD, including chests opened and closed between ticks. */
	fun onClose(screen: Any) {
		if (screen !is GuiChest) return
		val minecraft = Minecraft.getMinecraft()
		state.retainSession(minecraft.theWorld, minecraft.thePlayer, minecraft.netHandler)
		// EntityPlayerSP resets openContainer BEFORE closing the screen. The screen still
		// owns the final container here, before vanilla calls onContainerClosed on it.
		val container = screen.inventorySlots as? ContainerChest ?: return
		state.close(window(container))
	}

	private fun window(container: ContainerChest): EnderChestWindow<ItemStack> {
		val inventory = container.lowerChestInventory
		return EnderChestWindow(
			container,
			inventory.sizeInventory,
			inventory is InventoryEnderChest,
			inventory.name == I18n.format("container.enderchest"),
		) {
			List(inventory.sizeInventory) { slot ->
				inventory.getStackInSlot(slot)?.takeIf {
					it.stackSize > 0 && it.item != Item.getItemFromBlock(Blocks.air)
				}
			}
		}
	}

	/** Called at rightClickMouse HEAD, before input is cleared or a GUI can open. */
	@JvmStatic
	fun onUse() {
		val minecraft = Minecraft.getMinecraft()
		val world = minecraft.theWorld
		val player = minecraft.thePlayer
		state.retainSession(world, player, minecraft.netHandler)
		if (world == null || player == null) return
		val hit = minecraft.objectMouseOver
		state.useTarget(
			minecraft.currentScreen == null &&
				!player.isUsingItem &&
				hit?.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK &&
				world.getBlockState(hit.blockPos).block === Blocks.ender_chest &&
				!world.getBlockState(hit.blockPos.up()).block.isNormalCube &&
				(!player.isSneaking || player.heldItem == null)
		)
	}

	fun contents(): List<GameItemStack?>? {
		val minecraft = Minecraft.getMinecraft()
		// Also invalidate on reads, so a render between disconnect and the next tick is safe.
		state.retainSession(minecraft.theWorld, minecraft.thePlayer, minecraft.netHandler)
		return state.contents?.map { it?.let(::Minecraft189ItemStack) }
	}

	fun reset() = state.reset()
}

internal class EnderChestWindow<T : Any>(
	val identity: Any,
	val size: Int,
	val actualEnderInventory: Boolean,
	val vanillaEnderTitle: Boolean,
	val slots: () -> List<T?>,
)

/** Pure identity/correlation policy; copies both on observation and when exposing a snapshot. */
internal class EnderChestSession<T : Any>(private val copy: (T) -> T) {
	private var world: Any? = null
	private var player: Any? = null
	private var connection: Any? = null
	private var pendingTicks = 0
	private var seenWindow: Any? = null
	private var trackedWindow: Any? = null
	private var snapshot: List<T?>? = null

	val contents: List<T?>?
		get() = snapshot?.map { it?.let(copy) }

	fun retainSession(world: Any?, player: Any?, connection: Any?) {
		if (
			world == null || player == null || connection == null ||
			this.world !== world || this.player !== player || this.connection !== connection
		) reset()
		this.world = world
		this.player = player
		this.connection = connection
	}

	fun useTarget(enderChest: Boolean) {
		pendingTicks = if (enderChest) 20 else 0
	}

	/** null = no use input, false = used something else, true = used an Ender Chest. */
	fun observe(useTarget: Boolean?, window: EnderChestWindow<T>?) {
		if (world == null || player == null || connection == null) return
		if (pendingTicks > 0) pendingTicks--
		if (useTarget != null) useTarget(useTarget)
		observeWindow(window)
	}

	/** Closing is an observation boundary, not another tick of candidate expiry. */
	fun close(window: EnderChestWindow<T>) {
		if (world == null || player == null || connection == null) return
		observeWindow(window)
		observeWindow(null)
	}

	private fun observeWindow(window: EnderChestWindow<T>?) {
		if (window == null) {
			seenWindow = null
			trackedWindow = null
			return
		}
		if (window.identity !== seenWindow) {
			seenWindow = window.identity
			trackedWindow =
				if (
					window.size == 27 &&
					(window.actualEnderInventory ||
						(window.vanillaEnderTitle && pendingTicks > 0))
				) window.identity else null
			// Any open container consumes the candidate, including rejected/renamed chests.
			pendingTicks = 0
		}
		if (window.identity === trackedWindow && window.size == 27) {
			val slots = window.slots()
			if (slots.size == 27) snapshot = slots.map { it?.let(copy) }
		}
	}

	fun reset() {
		world = null
		player = null
		connection = null
		pendingTicks = 0
		seenWindow = null
		trackedWindow = null
		snapshot = null
	}
}
