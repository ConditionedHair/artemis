package com.github.conditioner.artemis.platform

import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.image.BufferedImage

abstract class GamePlatform {
	abstract val input: GameInput
	abstract val observations: GameObservations
	abstract val window: GameWindow
	abstract val worlds: GameWorlds
	abstract val player: GamePlayer?
	abstract val enderChestContents: List<GameItemStack?>?
	abstract val items: GameItems
	abstract val renderer: GuiRenderer
	abstract val font: FontRenderer
	abstract val currentScreen: Any?
	abstract val narrating: Boolean
	abstract var clipboard: String
	abstract val scaledWidth: Double
	abstract val scaledHeight: Double
	abstract val displayWidth: Int
	abstract val displayHeight: Int

	abstract fun displayScreen(screen: Any?)

	abstract fun openClientScreen()

	abstract fun playClick()

	abstract fun defaultResourcePack(): ResourcePackInfo

	abstract fun resourcePack(ignoreOverlay: Boolean): ResourcePackInfo

	abstract fun resourceLocation(path: String): Any

	abstract fun loadTexture(name: String, image: BufferedImage): Any

	abstract fun releaseTexture(name: String)
}
