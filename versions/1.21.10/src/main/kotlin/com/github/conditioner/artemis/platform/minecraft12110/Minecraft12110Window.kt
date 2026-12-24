package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.WindowBounds
import net.minecraft.client.Minecraft

internal object Minecraft12110Window : GameWindow {
	override val isFullscreen: Boolean
		get() = Minecraft.getInstance().window.isFullscreen

	override val isActive: Boolean
		get() = Minecraft.getInstance().isWindowActive

	override val bounds: WindowBounds
		get() = Minecraft.getInstance().window.let { WindowBounds(it.x, it.y, it.screenWidth, it.screenHeight) }

	override fun enterBorderless(): Unit = unsupportedBorderless()

	override fun restoreWindow(bounds: WindowBounds): Unit = unsupportedBorderless()

	private fun unsupportedBorderless(): Nothing =
		throw UnsupportedOperationException("Borderless window mode is not supported on Minecraft 1.21.10")
}
