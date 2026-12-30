package com.github.conditioner.artemis.ui.render

import com.github.conditioner.artemis.util.faded
import java.awt.Color

class FadedRenderer(val base: GuiRenderer) : GuiRenderer() {
	var alpha = 1.0
		set(value) {
			field = value.coerceIn(0.0, 1.0)
		}

	private fun fade(color: Color): Color = if (alpha >= 1.0) color else color.faded(alpha)

	private val menu by lazy(LazyThreadSafetyMode.NONE) { FadedRenderer(base.menuRenderer) }

	override val menuRenderer: GuiRenderer
		get() = if (base.menuRenderer === base) this else menu.also { it.alpha = alpha }

	private val title by lazy(LazyThreadSafetyMode.NONE) { FadedRenderer(base.titleRenderer) }

	override val titleRenderer: GuiRenderer
		get() = title.also { it.alpha = alpha }

	private val hud by lazy(LazyThreadSafetyMode.NONE) { FadedRenderer(base.hudRenderer) }

	override val hudRenderer: GuiRenderer
		get() = hud.also { it.alpha = alpha }

	override fun beginScreenLayer() = base.beginScreenLayer()

	override fun drawString(
		text: String,
		x: Double,
		y: Double,
		scaleX: Double,
		scaleY: Double,
		color: Color,
	) {
		if (alpha > 0.02) base.drawString(text, x, y, scaleX, scaleY, fade(color))
	}

	override fun stringWidth(text: String): Double = base.stringWidth(text)

	override val fontHeight: Int
		get() = base.fontHeight

	override fun enableScissor(x: Double, y: Double, width: Double, height: Double) =
		base.enableScissor(x, y, width, height)

	override fun disableScissor() = base.disableScissor()

	override fun drawRectangle(x: Double, y: Double, width: Double, height: Double, color: Color) =
		base.drawRectangle(x, y, width, height, fade(color))

	override fun drawRoundedRectangle(
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		radius: Double,
		color: Color,
	) = base.drawRoundedRectangle(x, y, width, height, radius, fade(color))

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
	) =
		base.drawImage(
			image, x, y, width, height, u, v, regionWidth, regionHeight, textureWidth, textureHeight, alpha,
		)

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
	) =
		base.drawImage(
			image, x, y, width, height, u, v, regionWidth, regionHeight, textureWidth, textureHeight,
			alpha * this.alpha,
		)

	override fun drawTriangle(
		x1: Double,
		y1: Double,
		x2: Double,
		y2: Double,
		x3: Double,
		y3: Double,
		color: Color,
	) = base.drawTriangle(x1, y1, x2, y2, x3, y3, fade(color))

	override fun drawLine(x1: Double, y1: Double, x2: Double, y2: Double, thickness: Double, color: Color) =
		base.drawLine(x1, y1, x2, y2, thickness, fade(color))

	override fun drawTriangleStrip(points: List<Pair<Double, Double>>, color: Color) =
		base.drawTriangleStrip(points, fade(color))

	override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double) {
		if (alpha >= 0.5) base.drawItem(item, x, y, scaleX, scaleY)
	}

	override fun drawItem(
		item: Any?,
		x: Double,
		y: Double,
		scaleX: Double,
		scaleY: Double,
		decorations: Boolean,
		countOverride: String?,
	) {
		if (alpha >= 0.5) base.drawItem(item, x, y, scaleX, scaleY, decorations, countOverride)
	}

	override fun drawHotbar(
		x: Double,
		y: Double,
		slots: Int,
		vertical: Boolean,
		scaleX: Double,
		scaleY: Double,
	) {
		if (alpha >= 0.5) base.drawHotbar(x, y, slots, vertical, scaleX, scaleY)
	}

	override fun drawDiscs(discs: List<Disc>) =
		base.drawDiscs(if (alpha >= 1.0) discs else discs.map { it.copy(color = fade(it.color)) })

	override fun drawArc(x: Double, y: Double, radius: Double, start: Int, end: Int, color: Color) =
		base.drawArc(x, y, radius, start, end, fade(color))

	override fun drawHollowArc(
		x: Double,
		y: Double,
		radius: Double,
		start: Int,
		end: Int,
		thickness: Double,
		color: Color,
	) = base.drawHollowArc(x, y, radius, start, end, thickness, fade(color))
}
