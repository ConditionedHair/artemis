package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.CloseGameEvent
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.impl.resourcepack.ResourcePackInfo
import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.GameItems
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.platform.GamePlayer
import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.PlatformInput
import com.github.conditioner.artemis.platform.minecraft189.ui.ClientGuiScreen
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.image.BufferedImage
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.util.ResourceLocation
import org.lwjgl.input.Mouse

class Minecraft189Platform : GamePlatform() {
	override val observations = Minecraft189GameObservations()
	override val window: GameWindow = Minecraft189Window()
	override val items: GameItems = Minecraft189Items()
	override val player: GamePlayer?
		get() = Minecraft.getMinecraft().thePlayer?.let { Minecraft189Player(it) }

	private val enderChestTracker by
		lazy(LazyThreadSafetyMode.NONE) { Minecraft189EnderChestTracker }

	init {
		PlatformInput.current = Minecraft189Input
		EventManager.register<TickEvent>(this) { enderChestTracker.tick() }
		EventManager.register<CloseGameEvent>(this) { enderChestTracker.reset() }
	}

	override val enderChestContents: List<GameItemStack?>?
		get() = enderChestTracker.contents()

	private val textureLocations = mutableMapOf<String, ResourceLocation>()

	override val renderer: GuiRenderer by lazy(LazyThreadSafetyMode.NONE) { Minecraft189Renderer() }

	override val font: FontRenderer by
		lazy(LazyThreadSafetyMode.NONE) { Minecraft189FontRenderer() }


	override val currentScreen: Any?
		get() = Minecraft.getMinecraft().currentScreen

	override fun displayScreen(screen: Any?) {
		Minecraft.getMinecraft().displayGuiScreen(screen as GuiScreen?)
	}

	override fun openClientScreen() {
		displayScreen(ClientGuiScreen())
	}

	override val scaledWidth: Double
		get() = ScaledResolution(Minecraft.getMinecraft()).scaledWidth_double

	override val scaledHeight: Double
		get() = ScaledResolution(Minecraft.getMinecraft()).scaledHeight_double

	override val displayWidth: Int
		get() = Minecraft.getMinecraft().displayWidth

	override val displayHeight: Int
		get() = Minecraft.getMinecraft().displayHeight

	override val mouseX: Double
		get() = guiMouseX(Mouse.getX())

	override val mouseY: Double
		get() = guiMouseY(Mouse.getY())

	override fun pollMouseWheel(): Int = Mouse.getDWheel()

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
}

internal fun guiMouseX(rawX: Int): Double {
	val client = Minecraft.getMinecraft()
	return rawX * ScaledResolution(client).scaledWidth_double / client.displayWidth.coerceAtLeast(1)
}

internal fun guiMouseY(rawY: Int): Double {
	val client = Minecraft.getMinecraft()
	val scaledHeight = ScaledResolution(client).scaledHeight_double
	return scaledHeight - rawY * scaledHeight / client.displayHeight.coerceAtLeast(1)
}
