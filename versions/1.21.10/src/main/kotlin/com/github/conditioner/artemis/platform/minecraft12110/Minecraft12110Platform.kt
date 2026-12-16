package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.coordinates.PositionSample
import com.github.conditioner.artemis.mod.impl.latency.LatencyConnection
import com.github.conditioner.artemis.mod.impl.latency.PingRequest
import com.github.conditioner.artemis.mod.impl.potions.PotionEntry
import com.github.conditioner.artemis.mod.impl.resourcepack.ResourcePackInfo
import com.github.conditioner.artemis.platform.EffectIcon
import com.github.conditioner.artemis.platform.GameItemStack
import com.github.conditioner.artemis.platform.GameItems
import com.github.conditioner.artemis.platform.GameObservations
import com.github.conditioner.artemis.platform.GamePlatform
import com.github.conditioner.artemis.platform.GamePlayer
import com.github.conditioner.artemis.platform.GameWindow
import com.github.conditioner.artemis.platform.PlatformInput
import com.github.conditioner.artemis.platform.WindowBounds
import com.github.conditioner.artemis.platform.minecraft12110.ui.ArtemisScreen
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.mojang.blaze3d.platform.NativeImage
import java.awt.Color
import java.awt.image.BufferedImage
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.Level
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

/** Native adapter for the vanilla 1.21.10 client. */
class Minecraft12110Platform : GamePlatform() {
	init {
		PlatformInput.current = Minecraft12110Input
	}

	private val minecraft: Minecraft get() = Minecraft.getInstance()
	private val nativeRenderer = Minecraft12110Renderer()

	override val renderer: GuiRenderer = nativeRenderer
	override val font: FontRenderer = object : FontRenderer() {
		override val fontHeight: Int get() = nativeRenderer.fontHeight

		override fun getStringWidth(text: String): Int = nativeRenderer.getStringWidth(text)

		override fun drawString(
			text: String,
			x: Double,
			y: Double,
			scaleX: Double,
			scaleY: Double,
			color: Color,
		) = nativeRenderer.drawString(text, x, y, scaleX, scaleY, color)
	}

	override val observations: GameObservations = object : GameObservations {
		override val fps: Int get() = minecraft.fps
		override val activeEffects: List<PotionEntry> get() = Minecraft12110Effects.active
		override val previewEffects: List<PotionEntry> get() = Minecraft12110Effects.preview

		override fun effectIcon(index: Int): EffectIcon? = Minecraft12110Effects.icon(index)

		override val connection: LatencyConnection
			get() {
				val listener = minecraft.connection ?: return LatencyConnection()
				if (minecraft.level == null) return LatencyConnection()
				val local = minecraft.isLocalServer
				return LatencyConnection(listener, if (local) null else minecraft.currentServer?.ip, local)
			}

		override fun ping(address: String): PingRequest = Minecraft12110StatusPing(address)

		override val clientPlayer: Any? get() = minecraft.player
		override val lookAt: Any? get() = minecraft.hitResult

		override fun getEntityPositionEyes(entity: Any?): Any? = (entity as? Entity)?.getEyePosition(1f)

		override fun getDistance(hit: Any?, eyes: Any?): Double {
			val target = hit as? HitResult ?: return -1.0
			return target.location.distanceTo(eyes as? Vec3 ?: return -1.0)
		}

		override val position: PositionSample?
			get() {
				val player = minecraft.player ?: return null
				val level = minecraft.level ?: return null
				val camera = minecraft.cameraEntity ?: player
				val dimension = when (level.dimension()) {
					Level.NETHER -> -1
					Level.END -> 1
					else -> 0
				}
				return PositionSample(
					player.x, player.y, player.z, camera.yRot.toDouble(), camera.xRot.toDouble(), dimension,
				)
			}
	}

	override val enderChestContents: List<GameItemStack?>? get() = Minecraft12110EnderChestTracker.contents()

	override val items: GameItems = Minecraft12110Items
	override val player: GamePlayer? get() = minecraft.player?.let(::Minecraft12110Player)

	override val window: GameWindow = object : GameWindow {
		override val isFullscreen: Boolean get() = minecraft.window.isFullscreen
		override val bounds: WindowBounds
			get() = minecraft.window.let { WindowBounds(it.x, it.y, it.screenWidth, it.screenHeight) }

		override fun enterBorderless(): Unit = unsupportedBorderless()

		override fun restoreWindow(bounds: WindowBounds): Unit = unsupportedBorderless()

		private fun unsupportedBorderless(): Nothing =
			throw UnsupportedOperationException("Borderless window mode is not supported on Minecraft 1.21.10")
	}

	override fun defaultResourcePack(): ResourcePackInfo = Minecraft12110ResourcePacks.defaultPack

	override fun resourcePack(ignoreOverlay: Boolean): ResourcePackInfo = Minecraft12110ResourcePacks.current(ignoreOverlay)

	override val currentScreen: Any? get() = minecraft.screen

	override fun openClientScreen() {
		if (minecraft.screen !is ArtemisScreen) minecraft.setScreen(ArtemisScreen())
	}

	override fun displayScreen(screen: Any?) {
		// If vanilla replaced the host, do not close the replacement during shared stack cleanup.
		if (screen != null || minecraft.screen is ArtemisScreen) minecraft.setScreen(screen as Screen?)
	}

	override val scaledWidth: Double get() = minecraft.window.guiScaledWidth.toDouble()
	override val scaledHeight: Double get() = minecraft.window.guiScaledHeight.toDouble()
	override val displayWidth: Int get() = minecraft.window.width
	override val displayHeight: Int get() = minecraft.window.height
	override val mouseX: Double get() = minecraft.mouseHandler.getScaledXPos(minecraft.window)
	override val mouseY: Double get() = minecraft.mouseHandler.getScaledYPos(minecraft.window)

	override fun pollMouseWheel(): Int = (minecraft.screen as? ArtemisScreen)?.pollMouseWheel() ?: 0

	override fun resourceLocation(path: String): Any =
		if (path.startsWith(Minecraft12110Effects.SPRITE_PREFIX)) {
			GuiSprite(ResourceLocation.parse(path.removePrefix(Minecraft12110Effects.SPRITE_PREFIX)))
		} else ResourceLocation.parse(path)

	override fun loadTexture(name: String, image: BufferedImage): Any {
		val id = ResourceLocation.fromNamespaceAndPath("artemis", "dynamic/$name")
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

	/** Render listeners submit into vanilla's current GUI frame. Do not store [graphics]. */
	fun render(graphics: GuiGraphics, action: () -> Unit) = nativeRenderer.render(graphics, action)
}
