package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.event.impl.RenderGuiEvent
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.platform.EnderChestSource
import com.github.conditioner.artemis.platform.GameInput
import com.github.conditioner.artemis.platform.GameItems
import com.github.conditioner.artemis.platform.GameObservations
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.platform.GamePlayer
import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.ResourcePackInfo
import com.github.conditioner.artemis.platform.minecraft12110.ui.ArtemisScreen
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.mojang.blaze3d.platform.NativeImage
import java.awt.image.BufferedImage
import java.util.Locale
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.render.state.GuiRenderState
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.resources.ResourceLocation

class Minecraft12110Platform : GamePlatform() {
	private val minecraft: Minecraft
		get() = Minecraft.getInstance()

	private val nativeRenderer = Minecraft12110Renderer()

	override val input: GameInput = Minecraft12110Input
	override val observations: GameObservations = Minecraft12110GameObservations
	override val window: GameWindow = Minecraft12110Window
	override val items: GameItems = Minecraft12110Items
	override val renderer: GuiRenderer = nativeRenderer
	override val font: FontRenderer = Minecraft12110FontRenderer(nativeRenderer)

	override val player: GamePlayer?
		get() = minecraft.player?.let(::Minecraft12110Player)

	override val enderChest: EnderChestSource = Minecraft12110EnderChest

	override val currentScreen: Any?
		get() = minecraft.screen

	override var clipboard: String
		get() = minecraft.keyboardHandler.clipboard
		set(text) {
			minecraft.keyboardHandler.clipboard = text
		}

	override fun displayScreen(screen: Any?) {
		if (screen != null || minecraft.screen is ArtemisScreen) minecraft.setScreen(screen as Screen?)
	}

	override fun openClientScreen() {
		if (minecraft.screen !is ArtemisScreen) minecraft.setScreen(ArtemisScreen())
	}

	override val scaledWidth: Double
		get() = minecraft.window.guiScaledWidth.toDouble()

	override val scaledHeight: Double
		get() = minecraft.window.guiScaledHeight.toDouble()

	override val displayWidth: Int
		get() = minecraft.window.width

	override val displayHeight: Int
		get() = minecraft.window.height

	override fun defaultResourcePack(): ResourcePackInfo = Minecraft12110ResourcePacks.defaultPack

	override fun resourcePack(ignoreOverlay: Boolean): ResourcePackInfo =
		Minecraft12110ResourcePacks.current(ignoreOverlay)

	override fun resourceLocation(path: String): Any =
		if (path.startsWith(Minecraft12110Effects.SPRITE_PREFIX)) {
			GuiSprite(ResourceLocation.parse(path.removePrefix(Minecraft12110Effects.SPRITE_PREFIX)))
		} else ResourceLocation.parse(path)

	override fun loadTexture(name: String, image: BufferedImage): Any {
		val id = dynamicTexture(name)
		val pixels = NativeImage(image.width, image.height, false)
		val texture = try {
			for (y in 0 until image.height) {
				for (x in 0 until image.width) pixels.setPixel(x, y, image.getRGB(x, y))
			}
			DynamicTexture({ id.toString() }, pixels)
		} catch (failure: RuntimeException) {
			pixels.close()
			throw failure
		}
		try {
			if (name == "menu-font.png") texture.setFilter(true, false)
			minecraft.textureManager.register(id, texture)
		} catch (failure: RuntimeException) {
			texture.close()
			throw failure
		}
		return id
	}

	override fun releaseTexture(name: String) = minecraft.textureManager.release(dynamicTexture(name))

	private fun dynamicTexture(name: String): ResourceLocation =
		ResourceLocation.fromNamespaceAndPath("artemis", "dynamic/${name.lowercase(Locale.ROOT)}")

	fun render(graphics: GuiGraphics, elements: GuiRenderState, action: () -> Unit) =
		nativeRenderer.render(graphics, elements, action)

	fun renderFrame(graphics: GuiGraphics, elements: GuiRenderState) {
		val game = Minecraft.getInstance()
		if (game.player != null && game.overlay == null) {
			render(graphics, elements) { RenderGuiEvent().call() }
		}
		Minecraft12110Splash.draw(graphics, elements)
	}
}
