package com.github.conditioner.artemis.platform

import com.github.conditioner.artemis.mod.impl.resourcepack.ResourcePackInfo
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.image.BufferedImage

abstract class GamePlatform {
	open val observations: GameObservations = object : GameObservations {}
	abstract val window: GameWindow
	abstract val player: GamePlayer?
	open val enderChestContents: List<GameItemStack?>?
		get() = null

	abstract val items: GameItems
	abstract val renderer: GuiRenderer
	abstract val font: FontRenderer
	abstract val currentScreen: Any?
	abstract val scaledWidth: Double
	abstract val scaledHeight: Double
	abstract val displayWidth: Int
	abstract val displayHeight: Int
	abstract val mouseX: Double
	abstract val mouseY: Double

	abstract fun displayScreen(screen: Any?)

	abstract fun openClientScreen()

	abstract fun pollMouseWheel(): Int

	open fun defaultResourcePack(): ResourcePackInfo = ResourcePackInfo.DEFAULT.copy(
		icon = resourceLocation("textures/misc/unknown_pack.png"),
	)

	open fun resourcePack(ignoreOverlay: Boolean): ResourcePackInfo = ResourcePackInfo.DEFAULT

	abstract fun resourceLocation(path: String): Any

	abstract fun loadTexture(name: String, image: BufferedImage): Any
}
