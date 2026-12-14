package com.github.conditioner.artemis.platform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.mod.impl.resourcepack.ResourcePackInfo
import com.github.conditioner.artemis.mod.Mod
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.image.BufferedImage

/** All game-version-specific access used by the shared runtime. */
abstract class GamePlatform {
	/** Native rendering hooks for an already registered, version-compatible mod. */
	open fun modTransformers(mod: Mod): List<ClassTransformer> = emptyList()
	open val observations: GameObservations = object : GameObservations {}
	abstract val window: GameWindow
	/** Current local player, or null outside a world. Never cached across world changes. */
	abstract val player: GamePlayer?
	/**
	 * Last observed Ender Chest in this session, or null when unknown. A known empty chest has
	 * 27 null slots. Read on the game thread. Never persisted across world/player changes.
	 */
	open val enderChestContents: List<GameItemStack?>?
		get() = null

	abstract val items: GameItems
	abstract val renderer: GuiRenderer
	abstract val font: FontRenderer
	abstract val transformers: List<ClassTransformer>
	abstract val currentScreen: Any?
	abstract val scaledWidth: Double
	abstract val scaledHeight: Double
	abstract val displayWidth: Int
	abstract val displayHeight: Int
	abstract val mouseX: Double
	abstract val mouseY: Double

	abstract fun displayScreen(screen: Any?)

	/** Opens the native screen that routes input to client-owned screens. */
	abstract fun openClientScreen()

	abstract fun pollMouseWheel(): Int

	/** Vanilla pack metadata and full-colour icon, also used by the HUD editor. Game thread only. */
	open fun defaultResourcePack(): ResourcePackInfo = ResourcePackInfo.DEFAULT.copy(
		icon = resourceLocation("textures/misc/unknown_pack.png"),
	)

	/** Active texture pack snapshot. Called on the game/render thread. */
	open fun resourcePack(ignoreOverlay: Boolean): ResourcePackInfo = ResourcePackInfo.DEFAULT

	abstract fun resourceLocation(path: String): Any

	/** Called on the game/render thread after its texture manager exists. */
	abstract fun loadTexture(name: String, image: BufferedImage): Any
}
