package com.github.conditioner.artemis.platform.minecraft12110.nametag

import com.github.conditioner.artemis.mod.impl.nametag.NametagStyle
import com.github.conditioner.artemis.mod.impl.nametag.NametagVisibility
import com.github.conditioner.artemis.mod.impl.nametag.NametagsMod
import com.mojang.blaze3d.vertex.PoseStack
import java.util.WeakHashMap
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.LightTexture
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer
import net.minecraft.client.renderer.state.CameraRenderState
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.TextColor
import net.minecraft.util.FormattedCharSequence
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f

/**
 * Native nametag side for 1.21.10. Visibility policy stays in [NametagVisibility]; this object only
 * maps it onto vanilla's extract/submit/feature pipeline. Game and render thread only.
 *
 * While the module is enabled, Artemis takes every label at NameTagFeatureRenderer.Storage.add, after
 * vanilla's eligibility (team, invisibility, distance, sneaking) has run, and paints it itself when
 * NameTagFeatureRenderer.render starts. Disabled, vanilla's own submissions are untouched.
 */
internal object Minecraft12110Nametags {
	private const val NAMETAG_SCALE = 0.025f

	// Vanilla 1.21.10 draws faint passes at 0x80 alpha and the text background 0.01 behind the glyphs.
	private const val FAINT = 0x80 / 255.0
	private const val BACKGROUND_DEPTH = -0.01f
	private var inventoryDepth = 0
	private val pending = WeakHashMap<NameTagFeatureRenderer.Storage, MutableList<Label>>()

	private class Label(
		val pose: Matrix4f,
		val text: FormattedCharSequence,
		val width: Int,
		val y: Float,
		val seeThrough: Boolean,
		val light: Int,
		val distance: Double,
		val style: NametagStyle,
	) {
		val x: Float get() = -width / 2f
	}

	private fun category(entity: Entity) = when (entity) {
		is Player -> NametagVisibility.Category.PLAYER
		is ArmorStand -> NametagVisibility.Category.ARMOR_STAND
		else -> NametagVisibility.Category.OTHER
	}

	private fun visible(entity: Entity, style: NametagStyle) =
		NametagVisibility.visible(style, category(entity), Minecraft.getInstance().options.hideGui)

	/** LivingEntityRenderer.shouldShowName: replaces only the Minecraft.renderNames() operand. */
	fun guiEnabled(vanilla: Boolean, entity: Entity): Boolean =
		NametagsMod.currentStyle()?.let { visible(entity, it) } ?: vanilla

	/** LivingEntityRenderer.shouldShowName: replaces only the camera-identity comparison. */
	fun isCameraEntity(entity: Entity, camera: Entity?): Boolean {
		if (entity !== camera) return false
		val client = Minecraft.getInstance()
		return entity !== client.player || !NametagVisibility.selfVisible(
			NametagsMod.currentStyle(), !client.options.cameraType.isFirstPerson, inventoryDepth > 0,
		)
	}

	/**
	 * EntityRenderer.extractRenderState, after shouldShowName. Renderers that bypass
	 * LivingEntityRenderer.shouldShowName (armour stands, non-living entities) still obey Hide All and F1.
	 */
	fun nameVisible(vanilla: Boolean, entity: Entity): Boolean =
		vanilla && NametagsMod.currentStyle()?.let { visible(entity, it) } != false

	/** InventoryScreen.renderEntityInInventory: the preview's render state is extracted here, synchronously. */
	fun inventoryRenderState(renderer: EntityRenderer<*, *>, entity: Entity, partialTick: Float): EntityRenderState {
		inventoryDepth++
		try {
			@Suppress("UNCHECKED_CAST")
			return (renderer as EntityRenderer<Entity, *>).createRenderState(entity, partialTick)
		} finally {
			inventoryDepth--
		}
	}

	/**
	 * Storage.add HEAD. Returns the attachment for vanilla to submit, or null so vanilla's own null-attachment
	 * exit skips a label Artemis has taken. Name and scoreboard lines both arrive here.
	 */
	fun submit(
		storage: NameTagFeatureRenderer.Storage,
		poseStack: PoseStack,
		attachment: Vec3?,
		yOffset: Int,
		text: Component,
		seeThrough: Boolean,
		light: Int,
		distance: Double,
		camera: CameraRenderState,
	): Vec3? {
		val style = NametagsMod.currentStyle() ?: return attachment
		if (attachment == null || style.hideAll) return null
		poseStack.pushPose()
		val pose = try {
			poseStack.translate(attachment.x, attachment.y + 0.5 + style.verticalOffset, attachment.z)
			poseStack.mulPose(camera.orientation)
			val scale = NAMETAG_SCALE * style.scale.toFloat()
			poseStack.scale(scale, -scale, scale)
			Matrix4f(poseStack.last().pose())
		} finally {
			poseStack.popPose()
		}
		val sequence = text.visualOrderText.let { if (style.customTextColor) uncolored(it) else it }
		val width = Minecraft.getInstance().font.width(sequence)
		pending.getOrPut(storage, ::ArrayList)
			.add(Label(pose, sequence, width, yOffset.toFloat(), seeThrough, light, distance, style))
		return null
	}

	/** NameTagFeatureRenderer.render HEAD, in vanilla's order: see-through passes far to near, then normal. */
	fun render(storage: NameTagFeatureRenderer.Storage, buffers: MultiBufferSource, font: Font) {
		val labels = pending[storage] ?: return
		for (label in labels.filter { it.seeThrough }.sortedByDescending { it.distance }) {
			background(label, buffers, true, label.light)
			text(label, buffers, font, label.style.textAlpha * FAINT, Font.DisplayMode.SEE_THROUGH, label.light)
		}
		for (label in labels) {
			if (label.seeThrough) {
				val light = LightTexture.lightCoordsWithEmission(label.light, 2)
				text(label, buffers, font, label.style.textAlpha, Font.DisplayMode.NORMAL, light)
			} else {
				// Sneaking: one faint, depth-tested pass, so no through-wall label.
				background(label, buffers, false, label.light)
				text(label, buffers, font, label.style.textAlpha * FAINT, Font.DisplayMode.NORMAL, label.light)
			}
		}
	}

	/** Storage.clear HEAD, once the frame's labels have been painted. */
	fun clear(storage: NameTagFeatureRenderer.Storage) {
		pending.remove(storage)
	}

	/** Keep bold/italic/obfuscation, drop every colour so the custom colour applies. */
	private fun uncolored(text: FormattedCharSequence) = FormattedCharSequence { sink ->
		text.accept { index, style, codePoint -> sink.accept(index, style.withColor(null as TextColor?), codePoint) }
	}

	private fun text(label: Label, buffers: MultiBufferSource, font: Font, opacity: Double, mode: Font.DisplayMode, light: Int) {
		if (opacity <= 0.0) return
		// Font promotes alpha 0..3 to opaque, as 1.8.9 did.
		val alpha = (opacity.coerceIn(0.0, 1.0) * 255.0).roundToInt().coerceIn(4, 255)
		val rgb = if (label.style.customTextColor) label.style.textColor.rgb and 0xffffff else 0xffffff
		font.drawInBatch(label.text, label.x, label.y, (alpha shl 24) or rgb, label.style.textShadow, label.pose, buffers, mode, 0, light)
	}

	/** A rounded rectangle fanned from its centre. Padding 1 and radius 0 match vanilla's box. */
	private fun background(label: Label, buffers: MultiBufferSource, seeThrough: Boolean, light: Int) {
		val style = label.style
		if (!style.background || style.backgroundAlpha <= 0.0) return
		val padding = style.padding.toFloat()
		val left = label.x - padding
		val right = label.x + label.width + padding
		val top = label.y - padding
		val bottom = label.y + 8f + padding
		val radius = style.cornerRadius.toFloat().coerceIn(0f, min((right - left) / 2f, (bottom - top) / 2f))
		val outline = buildList {
			for (corner in 0..3) {
				val centerX = if (corner == 0 || corner == 3) right - radius else left + radius
				val centerY = if (corner < 2) bottom - radius else top + radius
				for (step in 0..8) {
					val angle = Math.toRadians(corner * 90.0 + step * 90.0 / 8.0)
					add(centerX + cos(angle).toFloat() * radius to centerY + sin(angle).toFloat() * radius)
				}
			}
		}
		val alpha = (style.backgroundAlpha.coerceIn(0.0, 1.0) * 255.0).roundToInt()
		val color = (alpha shl 24) or (style.backgroundColor.rgb and 0xffffff)
		val consumer = buffers.getBuffer(if (seeThrough) RenderType.textBackgroundSeeThrough() else RenderType.textBackground())
		val centerX = (left + right) / 2f
		val centerY = (top + bottom) / 2f
		fun vertex(point: Pair<Float, Float>) {
			consumer.addVertex(label.pose, point.first, point.second, BACKGROUND_DEPTH).setColor(color).setLight(light)
		}
		// In text space the outline winds opposite to Font's glyph quads, so each wedge is reversed.
		// Quads mode: each wedge is a quad with a repeated last vertex.
		for (index in outline.indices) {
			val from = outline[index]
			val to = outline[(index + 1) % outline.size]
			vertex(centerX to centerY)
			vertex(to)
			vertex(from)
			vertex(from)
		}
	}
}
