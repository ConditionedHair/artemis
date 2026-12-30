package com.github.conditioner.artemis.platform

import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.image.BufferedImage

abstract class GamePlatform {
	abstract val input: GameInput
	abstract val observations: GameObservations
	abstract val window: GameWindow
	abstract val camera: GameCamera
	abstract val player: GamePlayer?
	abstract val enderChest: EnderChestSource
	abstract val items: GameItems
	abstract val renderer: GuiRenderer
	abstract val font: FontRenderer
	abstract val currentScreen: Any?
	abstract var clipboard: String
	abstract val scaledWidth: Double
	abstract val scaledHeight: Double
	abstract val displayWidth: Int
	abstract val displayHeight: Int

	val pixelsPerUnit: Double
		get() = displayWidth.coerceAtLeast(1) / scaledWidth.coerceAtLeast(1.0)

	abstract fun displayScreen(screen: Any?)

	abstract fun openClientScreen()

	abstract fun defaultResourcePack(): ResourcePackInfo

	abstract fun resourcePack(ignoreOverlay: Boolean): ResourcePackInfo

	abstract fun resourceLocation(path: String): Any

	abstract fun loadTexture(name: String, image: BufferedImage, smooth: Boolean = false): Any
}
