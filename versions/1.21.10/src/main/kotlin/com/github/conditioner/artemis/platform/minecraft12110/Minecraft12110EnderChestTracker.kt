package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.inventory.EnderChestSession
import com.github.conditioner.artemis.mod.impl.inventory.EnderChestWindow
import com.github.conditioner.artemis.platform.GameItemStack
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.world.item.ItemStack

/** Game-thread-only, session-local observations. No server inventory is queried or mutated. */
internal object Minecraft12110EnderChestTracker {
	private val state = EnderChestSession<ItemStack> { it.copy() }

	fun tick() {
		val minecraft = Minecraft.getInstance()
		if (!retainSession(minecraft)) return
		state.tick((minecraft.screen as? ContainerScreen)?.let(::window))
	}

	/** AbstractContainerScreen.removed HEAD, so chests opened and closed between ticks are still seen. */
	fun onClose(screen: Any) {
		if (screen !is ContainerScreen) return
		if (retainSession(Minecraft.getInstance())) state.close(window(screen))
	}

	fun contents(): List<GameItemStack?>? {
		// Also invalidate on reads, so a render between disconnect and the next tick is safe.
		retainSession(Minecraft.getInstance())
		return state.contents?.map { it?.let(::Minecraft12110ItemStack) }
	}

	fun reset() = state.reset()

	private fun retainSession(minecraft: Minecraft): Boolean {
		val world = minecraft.level
		val player = minecraft.player
		val connection = minecraft.connection
		state.retainSession(world, player, connection)
		return world != null && player != null && connection != null
	}

	/**
	 * Unlike 1.8.9, the open-screen packet keeps the title's translation key. Vanilla Ender Chests
	 * send `container.enderchest`; renamed chests send their custom name, so the key alone is trusted.
	 */
	private fun window(screen: ContainerScreen): EnderChestWindow<ItemStack> {
		val container = screen.menu.container
		val enderTitle = (screen.title.contents as? TranslatableContents)?.key == "container.enderchest"
		return EnderChestWindow(screen.menu, container.containerSize, enderTitle, enderTitle) {
			List(container.containerSize) { slot -> container.getItem(slot).takeUnless { it.isEmpty } }
		}
	}
}
