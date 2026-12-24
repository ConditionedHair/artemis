package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.platform.EnderChestSource
import com.github.conditioner.artemis.platform.EnderChestWindow
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.network.chat.contents.TranslatableContents

internal object Minecraft12110EnderChest : EnderChestSource {
	override val world: Any?
		get() = Minecraft.getInstance().level

	override fun window(screen: Any?): EnderChestWindow? {
		if (screen !is ContainerScreen) return null
		val container = screen.menu.container
		val enderTitle = (screen.title.contents as? TranslatableContents)?.key == "container.enderchest"
		return EnderChestWindow(screen.menu, container.containerSize, enderTitle, enderTitle) {
			List(container.containerSize) { slot ->
				container.getItem(slot).takeUnless { it.isEmpty }?.let { Minecraft12110ItemStack(it.copy()) }
			}
		}
	}
}
