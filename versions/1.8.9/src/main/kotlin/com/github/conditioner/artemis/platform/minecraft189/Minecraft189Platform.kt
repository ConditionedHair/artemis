package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GameObservations
import com.github.conditioner.artemis.platform.EnderChestSource
import com.github.conditioner.artemis.platform.GameCamera
import com.github.conditioner.artemis.platform.GameInput
import com.github.conditioner.artemis.platform.ResourcePackInfo
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.InputEvent
import com.github.conditioner.artemis.platform.GameItems
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.platform.GamePlayer
import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.minecraft189.ui.ArtemisScreen
import com.github.conditioner.artemis.ui.chrome.Typeface
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.image.BufferedImage
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.util.ResourceLocation
import org.lwjgl.opengl.GL11

class Minecraft189Platform : GamePlatform() {
	private val textureLocations = mutableMapOf<String, ResourceLocation>()

	override val input: GameInput = Minecraft189Input
	override val observations: GameObservations = Minecraft189GameObservations
	override val window: GameWindow = Minecraft189Window
	override val camera: GameCamera = Minecraft189Freelook
	override val items: GameItems = Minecraft189Items
	override val renderer: GuiRenderer by lazy(LazyThreadSafetyMode.NONE) { Minecraft189Renderer() }
	override val font: FontRenderer = Minecraft189Typeface(Typeface.HUD)

	override val player: GamePlayer?
		get() = Minecraft.getMinecraft().thePlayer?.let(::Minecraft189Player)

	override val enderChest: EnderChestSource = Minecraft189EnderChest

	init {
		EventManager.register<InputEvent> {
			if (it.action != InputEvent.Action.RELEASE) Minecraft189Splash.dismiss()
		}
	}

	override val currentScreen: Any?
		get() = Minecraft.getMinecraft().currentScreen

	override var clipboard: String
		get() = GuiScreen.getClipboardString()
		set(text) = GuiScreen.setClipboardString(text)

	override fun displayScreen(screen: Any?) {
		Minecraft.getMinecraft().displayGuiScreen(screen as GuiScreen?)
	}

	override fun openClientScreen() {
		displayScreen(ArtemisScreen())
	}

	override val scaledWidth: Double
		get() = ScaledResolution(Minecraft.getMinecraft()).scaledWidth_double

	override val scaledHeight: Double
		get() = ScaledResolution(Minecraft.getMinecraft()).scaledHeight_double

	override val displayWidth: Int
		get() = Minecraft.getMinecraft().displayWidth

	override val displayHeight: Int
		get() = Minecraft.getMinecraft().displayHeight

	override fun defaultResourcePack(): ResourcePackInfo = Minecraft189ResourcePacks.defaultPack

	override fun resourcePack(ignoreOverlay: Boolean): ResourcePackInfo =
		Minecraft189ResourcePacks.current(ignoreOverlay)

	override fun resourceLocation(path: String): Any = ResourceLocation(path)

	override fun loadTexture(name: String, image: BufferedImage, smooth: Boolean): Any {
		val texture = DynamicTexture(image)
		if (smooth) {
			GlStateManager.bindTexture(texture.glTextureId)
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
		}
		val location =
			try {
				Minecraft.getMinecraft().textureManager.getDynamicTextureLocation(name, texture)
			} catch (failure: RuntimeException) {
				texture.deleteGlTexture()
				throw failure
			}
		val previous = textureLocations.put(name, location)
		if (previous != null) Minecraft.getMinecraft().textureManager.deleteTexture(previous)
		return location
	}
}
