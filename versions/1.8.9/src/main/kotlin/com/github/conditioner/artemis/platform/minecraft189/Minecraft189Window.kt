package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.WindowBounds
import net.minecraft.client.Minecraft
import org.lwjgl.opengl.Display
import org.lwjgl.opengl.DisplayMode

/**
 * Pylon runs Minecraft's fullscreen as a borderless desktop window (`-Dpylon.fullscreen=borderless`),
 * so entering borderless needs no native work. Leaving it only restores the saved windowed bounds.
 */
class Minecraft189Window : GameWindow {
	override val isFullscreen: Boolean
		get() = Minecraft.getMinecraft().isFullScreen

	override val bounds: WindowBounds
		get() =
			WindowBounds(Display.getX(), Display.getY(), Display.getWidth(), Display.getHeight())

	override fun enterBorderless() = Unit

	override fun restoreWindow(bounds: WindowBounds) {
		Display.setDisplayMode(DisplayMode(bounds.width, bounds.height))
		Display.setLocation(bounds.x, bounds.y)
	}
}
