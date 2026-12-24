package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.GameObservations
import com.github.conditioner.artemis.platform.GameInput
import com.github.conditioner.artemis.platform.ResourcePackInfo
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.CloseGameEvent
import com.github.conditioner.artemis.event.impl.ContainerCloseEvent
import com.github.conditioner.artemis.event.impl.InputEvent
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.GameItems
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.platform.GamePlayer
import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.GameWorlds
import com.github.conditioner.artemis.platform.minecraft189.ui.ArtemisScreen
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.image.BufferedImage
import net.minecraft.client.Minecraft
import net.minecraft.client.audio.PositionedSoundRecord
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.client.renderer.texture.TextureUtil
import net.minecraft.util.ResourceLocation

class Minecraft189Platform : GamePlatform() {
	private val textureLocations = mutableMapOf<String, ResourceLocation>()

	override val input: GameInput = Minecraft189Input
	override val observations: GameObservations = Minecraft189GameObservations
	override val window: GameWindow = Minecraft189Window
	override val worlds: GameWorlds = Minecraft189Worlds
	override val items: GameItems = Minecraft189Items
	override val renderer: GuiRenderer by lazy(LazyThreadSafetyMode.NONE) { Minecraft189Renderer() }
	override val font: FontRenderer = Minecraft189FontRenderer

	override val player: GamePlayer?
		get() = Minecraft.getMinecraft().thePlayer?.let(::Minecraft189Player)

	override val enderChestContents: List<GameItemStack?>?
		get() = Minecraft189EnderChestTracker.contents()

	init {
		EventManager.register<TickEvent> { Minecraft189EnderChestTracker.tick() }
		EventManager.register<InputEvent> {
			if (it.action != InputEvent.Action.RELEASE) Minecraft189Splash.dismiss()
		}
		EventManager.register<ContainerCloseEvent> { Minecraft189EnderChestTracker.onClose(it.screen) }
		EventManager.register<CloseGameEvent> { Minecraft189EnderChestTracker.reset() }
	}

	override val currentScreen: Any?
		get() = Minecraft.getMinecraft().currentScreen

	override val narrating: Boolean = false

	override var clipboard: String
		get() = GuiScreen.getClipboardString()
		set(text) = GuiScreen.setClipboardString(text)

	override fun displayScreen(screen: Any?) {
		Minecraft.getMinecraft().displayGuiScreen(screen as GuiScreen?)
	}

	override fun openClientScreen() {
		displayScreen(ArtemisScreen())
	}

	override fun playClick() =
		Minecraft.getMinecraft().soundHandler.playSound(PositionedSoundRecord.create(ResourceLocation("gui.button.press"), 1f))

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

	override fun loadTexture(name: String, image: BufferedImage): Any {
		val texture = DynamicTexture(image)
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

	override fun releaseTexture(name: String) {
		val location = textureLocations.remove(name) ?: return
		val textures = Minecraft.getMinecraft().textureManager
		textures.deleteTexture(location)
		textures.loadTexture(location, TextureUtil.missingTexture)
	}
}
