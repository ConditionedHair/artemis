package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.inventory.EnderChestSession
import com.github.conditioner.artemis.mod.impl.inventory.EnderChestWindow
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
		state.tick(window)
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
