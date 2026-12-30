package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.util.ImageResources
import com.github.conditioner.artemis.ui.chrome.Typeface
import com.github.conditioner.artemis.ui.chrome.TypefaceMetrics
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.ShapeMesh
import java.awt.Color
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.render.state.GuiRenderState
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import org.joml.Matrix3x2f

internal class Minecraft12110Renderer private constructor(
	private val frame: Frame,
	private val face: Typeface?,
) : GuiRenderer() {
	constructor() : this(Frame(), null)

	private class Frame {
		var graphics: GuiGraphics? = null
		var elements: GuiRenderState? = null
		var scissor: ScreenRectangle? = null
		var shapes: ShapeBatchRenderState? = null

		fun flush() {
			val batch = shapes ?: return
			shapes = null
			elements?.submitGuiElement(batch)
		}
	}

	private val graphics: GuiGraphics
		get() = checkNotNull(frame.graphics) { "Artemis drawing requires an active GuiGraphics frame" }
	private val vanillaFont get() = Minecraft.getInstance().font

	override val menuRenderer: GuiRenderer by lazy(LazyThreadSafetyMode.NONE) {
		if (face != null) this else Minecraft12110Renderer(frame, Typeface.TEXT)
	}

	override val titleRenderer: GuiRenderer by lazy(LazyThreadSafetyMode.NONE) { Minecraft12110Renderer(frame, Typeface.TITLE) }

	override val hudRenderer: GuiRenderer by lazy(LazyThreadSafetyMode.NONE) { Minecraft12110Renderer(frame, Typeface.HUD) }

	fun render(graphics: GuiGraphics, elements: GuiRenderState, action: () -> Unit) {
		check(frame.graphics == null) { "Nested Artemis GUI frames are not supported" }
		frame.graphics = graphics
		frame.elements = elements
		try {
			action()
		} finally {
			try {
				frame.flush()
				disableScissor()
			} finally {
				frame.graphics = null
				frame.elements = null
				frame.shapes = null
			}
		}
	}

	override fun beginScreenLayer() {
		frame.flush()
		disableScissor()
		graphics.nextStratum()
	}

	override val fontHeight: Int get() = face?.lineHeight ?: vanillaFont.lineHeight

	override fun stringWidth(text: String): Double =
		if (face != null && face.supports(text)) face.width(text) else vanillaFont.width(text).toDouble()

	override fun drawString(
		text: String,
		x: Double,
		y: Double,
		scaleX: Double,
		scaleY: Double,
		color: Color,
	) {
		if (text.isEmpty() || color.alpha == 0 || scaleX == 0.0 || scaleY == 0.0) return
		val atlas = if (face != null && face.supports(text)) {
			(ImageResources.texture(face.atlas, face.texelsPerUnit(scaleY)) as? ResourceLocation)?.takeIf { it.namespace == "artemis" }
		} else null
		val drop = if (face != null && atlas == null) (face.fallbackDrop + VANILLA_INSET) * scaleY else 0.0
		withPose(x, y + drop, scaleX, scaleY) {
			if (face == null || atlas == null) {
				graphics.drawString(vanillaFont, text, 0, 0, color.rgb, false)
			} else {
				val scale = TypefaceMetrics.SCALE
				var left = 0.0
				TypefaceMetrics.glyphs(text) { index, formatting ->
					if (index != 0) {
						val width = face.cellWidth(index)
						withPose(left - 2 * scale, face.baseline - 58 * scale, scale, scale) {
							graphics.blit(
								RenderPipelines.GUI_TEXTURED, atlas, 0, 0,
								(index % 16 * 64).toFloat(), (index / 16 * 80).toFloat(),
								width, 80, width, 80, 1024, 512,
								TypefaceMetrics.color(formatting, color).rgb,
							)
						}
					}
					left += face.advance(index)
				}
			}
		}
	}

	override fun enableScissor(x: Double, y: Double, width: Double, height: Double) {
		frame.flush()
		disableScissor()
		val left = floor(x).toInt()
		val top = floor(y).toInt()
		val right = if (width > 0.0) ceil(x + width).toInt() else left
		val bottom = if (height > 0.0) ceil(y + height).toInt() else top
		graphics.enableScissor(left, top, right, bottom)
		frame.scissor = ScreenRectangle(left, top, right - left, bottom - top).transformAxisAligned(Matrix3x2f(graphics.pose()))
	}

	override fun disableScissor() {
		if (frame.scissor == null) return
		frame.flush()
		graphics.disableScissor()
		frame.scissor = null
	}

	override fun drawRectangle(x: Double, y: Double, width: Double, height: Double, color: Color) {
		if (width <= 0.0 || height <= 0.0 || color.alpha == 0) return
		paint(color) { visibleRectangle(x, y, width, height) }
	}

	override fun drawRoundedRectangle(
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		radius: Double,
		color: Color,
	) {
		if (width <= 0.0 || height <= 0.0 || color.alpha == 0) return
		val corner = radius.coerceIn(0.0, minOf(width, height) / 2)
		paint(color) { if (corner == 0.0) visibleRectangle(x, y, width, height) else roundedRectangle(x, y, width, height, corner) }
	}

	override fun drawDiscs(discs: List<Disc>) {
		for ((x, y, radius, color) in discs) {
			if (color.alpha > 0 && radius > 0.0) paint(color) { disc(x, y, radius) }
		}
	}

	override fun drawLine(x1: Double, y1: Double, x2: Double, y2: Double, thickness: Double, color: Color) {
		if (color.alpha == 0) return
		paint(color) { line(x1, y1, x2, y2, thickness) }
	}

	override fun drawTriangleStrip(points: List<Pair<Double, Double>>, color: Color) {
		if (color.alpha != 0) paint(color) { strip(points) }
	}

	override fun drawImage(
		image: Any?,
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		u: Double,
		v: Double,
		regionWidth: Double,
		regionHeight: Double,
		textureWidth: Double,
		textureHeight: Double,
	) {
		if (image is GuiSprite) {
			if (width != 0.0 && height != 0.0) {
				withPose(x, y, width, height) { graphics.blitSprite(RenderPipelines.GUI_TEXTURED, image.location, 0, 0, 1, 1) }
			}
			return
		}
		val location = image as? ResourceLocation ?: return
		if (width == 0.0 || height == 0.0 || textureWidth <= 0.0 || textureHeight <= 0.0) return
		withPose(x, y, width, height) {
			graphics.blit(
				location, 0, 0, 1, 1,
				(u / textureWidth).toFloat(), ((u + regionWidth) / textureWidth).toFloat(),
				(v / textureHeight).toFloat(), ((v + regionHeight) / textureHeight).toFloat(),
			)
		}
	}

	override fun drawImage(
		image: Any?,
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		u: Double,
		v: Double,
		regionWidth: Double,
		regionHeight: Double,
		textureWidth: Double,
		textureHeight: Double,
		alpha: Double,
	) {
		if (alpha >= 1.0) {
			drawImage(image, x, y, width, height, u, v, regionWidth, regionHeight, textureWidth, textureHeight)
			return
		}
		if (!(alpha > 0.0) || width == 0.0 || height == 0.0) return
		if (image is GuiSprite) {
			withPose(x, y, width, height) {
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, image.location, 0, 0, 1, 1, alpha.toFloat())
			}
			return
		}
		val location = image as? ResourceLocation ?: return
		if (textureWidth <= 0.0 || textureHeight <= 0.0) return
		withPose(x, y, width, height) {
			graphics.blit(
				RenderPipelines.GUI_TEXTURED, location, 0, 0, u.toFloat(), v.toFloat(), 1, 1,
				regionWidth.roundToInt(), regionHeight.roundToInt(), textureWidth.roundToInt(), textureHeight.roundToInt(),
				Color(255, 255, 255, (alpha * 255).roundToInt()).rgb,
			)
		}
	}

	override fun drawTriangle(
		x1: Double,
		y1: Double,
		x2: Double,
		y2: Double,
		x3: Double,
		y3: Double,
		color: Color,
	) {
		if (color.alpha == 0) return
		paint(color) { triangle(x1, y1, x2, y2, x3, y3) }
	}

	private inline fun paint(color: Color, add: ShapeMesh.() -> Unit) {
		val batch =
			frame.shapes ?: ShapeBatchRenderState(Matrix3x2f(graphics.pose()), frame.scissor, 1.0 / Minecraft.getInstance().window.guiScale)
				.also { frame.shapes = it }
		batch.color = color.rgb
		batch.add()
	}

	override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double) =
		drawItem(item, x, y, scaleX, scaleY, false, null)

	override fun drawItem(
		item: Any?,
		x: Double,
		y: Double,
		scaleX: Double,
		scaleY: Double,
		decorations: Boolean,
		countOverride: String?,
	) {
		val stack = item as? ItemStack ?: return
		if (stack.isEmpty || scaleX == 0.0 || scaleY == 0.0) return
		withPose(x, y, scaleX, scaleY) {
			graphics.renderFakeItem(stack, 0, 0)
			if (decorations) graphics.renderItemDecorations(vanillaFont, stack, 0, 0, countOverride)
		}
	}

	override fun drawHotbar(
		x: Double,
		y: Double,
		slots: Int,
		vertical: Boolean,
		scaleX: Double,
		scaleY: Double,
	) {
		require(slots in 1..5) { "Hotbar slots must be between 1 and 5" }
		if (scaleX == 0.0 || scaleY == 0.0) return
		withPose(x, y, scaleX, scaleY) {
			if (vertical) graphics.pose().translate(22f, 0f).rotate((Math.PI / 2).toFloat())
			val stripWidth = slots * 20 + 1
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, hotbarSprite, 182, 22, 0, 0, 0, 0, stripWidth, 22)
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, hotbarSprite, 182, 22, 181, 0, stripWidth, 0, 1, 22)
		}
	}

	override fun drawArc(x: Double, y: Double, radius: Double, start: Int, end: Int, color: Color) =
		drawSector(x, y, radius, 0.0, start, end, color)

	override fun drawHollowArc(
		x: Double,
		y: Double,
		radius: Double,
		start: Int,
		end: Int,
		thickness: Double,
		color: Color,
	) {
		if (thickness > 0.0) drawSector(x, y, radius, (radius - thickness).coerceAtLeast(0.0), start, end, color)
	}

	private fun drawSector(
		x: Double,
		y: Double,
		radius: Double,
		innerRadius: Double,
		start: Int,
		end: Int,
		color: Color,
	) {
		if (!radius.isFinite() || radius <= 0.0 || end <= start || color.alpha == 0) return
		val span = end.toDouble() - start
		val from = Math.floorMod(start, 360)
		val cells = (radius * 4).roundToInt().coerceIn(2, 512).let { it + (it and 1) }
		val step = 2 * radius / cells
		val outerSquared = radius * radius
		val innerSquared = innerRadius * innerRadius
		for (row in 0 until cells) {
			val dy = (row + 0.5) * step - radius
			var left = -1
			for (col in 0..cells) {
				val dx = (col + 0.5) * step - radius
				val distance = dx * dx + dy * dy
				val inside = col < cells && distance in innerSquared..outerSquared &&
					(span >= 360.0 || (Math.toDegrees(atan2(-dx, -dy)) - from + 720.0) % 360.0 < span)
				if (inside) {
					if (left < 0) left = col
				} else if (left >= 0) {
					paint(color) { rectangle(x - radius + left * step, y - radius + row * step, (col - left) * step, step) }
					left = -1
				}
			}
		}
	}

	private companion object {
		const val VANILLA_INSET = 1.0
		val hotbarSprite: ResourceLocation = ResourceLocation.withDefaultNamespace("hud/hotbar")
	}

	private inline fun withPose(x: Double, y: Double, scaleX: Double, scaleY: Double, draw: () -> Unit) {
		frame.flush()
		val pose = graphics.pose().pushMatrix()
		try {
			pose.translate(x.toFloat(), y.toFloat()).scale(scaleX.toFloat(), scaleY.toFloat())
			draw()
		} finally {
			pose.popMatrix()
		}
	}
}
