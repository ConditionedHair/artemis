package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.WindowBounds
import net.minecraft.client.Minecraft
import org.lwjgl.opengl.Display
import org.lwjgl.opengl.DisplayMode

internal object Minecraft189Window : GameWindow {
	override val isFullscreen: Boolean
		get() = Minecraft.getMinecraft().isFullScreen

	override val isActive: Boolean
		get() = Display.isActive()

	override val bounds: WindowBounds
		get() =
			WindowBounds(
				Display.getX(),
				Display.getY(),
				windowWidth ?: Display.getWidth(),
				windowHeight ?: Display.getHeight(),
			)

	override fun enterBorderless() = Unit

	override fun restoreWindow(bounds: WindowBounds) {
		Display.setDisplayMode(DisplayMode(bounds.width, bounds.height))
		Display.setLocation(bounds.x, bounds.y)
	}

	private val pylonDisplay: Any? by lazy {
		runCatching {
			Display::class.java.getDeclaredField("SDL").apply { isAccessible = true }.get(null)
		}.getOrNull()
	}

	private fun pylonSize(method: String): Int? =
		pylonDisplay?.let { display ->
			runCatching { display.javaClass.getMethod(method).invoke(display) as Int }
				.getOrNull()
				?.takeIf { it > 0 }
		}

	private val windowWidth: Int?
		get() = pylonSize("getWindowWidth")

	private val windowHeight: Int?
		get() = pylonSize("getWindowHeight")
}
