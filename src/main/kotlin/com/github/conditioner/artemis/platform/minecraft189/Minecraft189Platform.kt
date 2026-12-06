package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.game.CloseGameEvent
import com.github.conditioner.artemis.event.impl.game.TickEvent
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.mod.impl.resourcepack.ResourcePackInfo
import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.GameItems
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.platform.GamePlayer
import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.minecraft189.transform.ClientLifecycleTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.ContainerScreenTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.EntityLivingBaseTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.GuiIngameTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.JumpTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.MainMenuTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.MouseMotionTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NametagRenderTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NametagLivingTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NametagInventoryTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NativeBackgroundTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NativeOptionSliderTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NativePageSliderTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.NativeVolumeSliderTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.OptiFineShaderSliderTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.VanillaButtonTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.ScreenInputTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.WorldRendererTransformer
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

/** OptiFine 1.8.9 adapter. Shared runtime code does not depend on Minecraft types. */
class Minecraft189Platform : GamePlatform() {
	override val window: GameWindow = Minecraft189Window()
	override val items: GameItems = Minecraft189Items()
	override val player: GamePlayer?
		get() = Minecraft.getMinecraft().thePlayer?.let { Minecraft189Player(it) }

	private val enderChestTracker by
		lazy(LazyThreadSafetyMode.NONE) { Minecraft189EnderChestTracker }

	init {
		EventManager.register<TickEvent>(this) { enderChestTracker.tick() }
		EventManager.register<CloseGameEvent>(this) { enderChestTracker.reset() }
	}

	override val enderChestContents: List<GameItemStack?>?
		get() = enderChestTracker.contents()

	// Texture allocation and replacement are game-thread-owned.
	private val textureLocations = mutableMapOf<String, ResourceLocation>()

	override val renderer: GuiRenderer by lazy(LazyThreadSafetyMode.NONE) { Minecraft189Renderer() }

	override val font: FontRenderer by
		lazy(LazyThreadSafetyMode.NONE) { Minecraft189FontRenderer() }

	override val transformers: List<ClassTransformer>
		get() =
			listOf(
				ClientLifecycleTransformer(),
				ContainerScreenTransformer(),
				WorldRendererTransformer(),
				GuiIngameTransformer(),
				ScreenInputTransformer(),
				MouseMotionTransformer(),
				EntityLivingBaseTransformer(),
				NametagRenderTransformer(),
				NametagLivingTransformer(),
				NametagInventoryTransformer(),
				MainMenuTransformer(),
				NativeBackgroundTransformer(),
				NativeOptionSliderTransformer(),
				NativePageSliderTransformer(),
				NativeVolumeSliderTransformer(),
				OptiFineShaderSliderTransformer(),
				VanillaButtonTransformer(),
				JumpTransformer(),
			)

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
		get() = Mouse.getX() * scaledWidth / displayWidth.coerceAtLeast(1)

	override val mouseY: Double
		get() = scaledHeight - Mouse.getY() * scaledHeight / displayHeight.coerceAtLeast(1)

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
