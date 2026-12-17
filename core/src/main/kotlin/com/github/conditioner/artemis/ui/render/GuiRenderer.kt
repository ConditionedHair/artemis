package com.github.conditioner.artemis.ui.render

import java.awt.Color

/** GUI-space drawing seam; version adapters own game objects, font access and GL state. */
abstract class GuiRenderer {
	/** Built-in menu typography; HUD and external legacy drawing keep this renderer. */
	open val menuRenderer: GuiRenderer
		get() = this

	/** Starts a foreground screen without inheriting depth written by earlier screens. */
	open fun beginScreenLayer() {}

	abstract fun drawString(
		text: String,
		x: Double,
		y: Double,
		scaleX: Double,
		scaleY: Double,
		color: Color,
	)

	abstract fun getStringWidth(text: String): Int

	abstract val fontHeight: Int

	/** Replaces the current clip, without maintaining a nested clip stack. */
	abstract fun enableScissor(x: Double, y: Double, width: Double, height: Double)

	abstract fun disableScissor()

	abstract fun drawRectangle(x: Double, y: Double, width: Double, height: Double, color: Color)

	/** Filled rounded surface with non-overlapping regions, including translucent colours. */
	fun drawRoundedRectangle(
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		radius: Double,
		color: Color,
	) {
		if (width <= 0.0 || height <= 0.0) return
		val r = radius.coerceIn(0.0, minOf(width, height) / 2.0)
		if (r == 0.0) {
			drawRectangle(x, y, width, height, color)
			return
		}
		if (height > r * 2) drawRectangle(x, y + r, width, height - r * 2, color)
		if (width > r * 2) {
			drawRectangle(x + r, y, width - r * 2, r, color)
			drawRectangle(x + r, y + height - r, width - r * 2, r, color)
		}
		drawArc(x + r, y + r, r, 0, 90, color)
		drawArc(x + width - r, y + r, r, 270, 360, color)
		drawArc(x + r, y + height - r, r, 90, 180, color)
		drawArc(x + width - r, y + height - r, r, 180, 270, color)
	}

	abstract fun drawGradientRectangle(
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		top: Color,
		bottom: Color,
	)

	abstract fun drawImage(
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
	)

	/** [drawImage] multiplied by [alpha]; adapters without a tinted path draw opaque above half. */
	open fun drawImage(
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
		if (alpha >= 0.5) {
			drawImage(image, x, y, width, height, u, v, regionWidth, regionHeight, textureWidth, textureHeight)
		}
	}

	/**
	 * Filled triangle in GUI coordinates. The fallback scans half-unit strips; adapters should draw
	 * one native triangle instead.
	 */
	open fun drawTriangle(
		x1: Double,
		y1: Double,
		x2: Double,
		y2: Double,
		x3: Double,
		y3: Double,
		color: Color,
	) {
		if (color.alpha == 0) return
		val top = minOf(y1, y2, y3)
		val bottom = maxOf(y1, y2, y3)
		val step = 0.5
		var y = top
		while (y < bottom) {
			val middle = y + step / 2
			var left = Double.POSITIVE_INFINITY
			var right = Double.NEGATIVE_INFINITY
			fun edge(ax: Double, ay: Double, bx: Double, by: Double) {
				if ((middle < ay) == (middle < by)) return
				val x = ax + (middle - ay) / (by - ay) * (bx - ax)
				left = minOf(left, x)
				right = maxOf(right, x)
			}
			edge(x1, y1, x2, y2)
			edge(x2, y2, x3, y3)
			edge(x3, y3, x1, y1)
			if (right > left) drawRectangle(left, y, right - left, minOf(step, bottom - y), color)
			y += step
		}
	}

	abstract fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double)

	/**
	 * Optional vanilla stack count and durability overlays; legacy adapters still draw the icon.
	 */
	open fun drawItem(
		item: Any?,
		x: Double,
		y: Double,
		scaleX: Double,
		scaleY: Double,
		decorations: Boolean,
		countOverride: String?,
	) {
		drawItem(item, x, y, scaleX, scaleY)
	}

	/** A resource-pack hotbar strip, 20 * slots + 2 by 22 pixels, rotated when vertical. */
	open fun drawHotbar(
		x: Double,
		y: Double,
		slots: Int,
		vertical: Boolean,
		scaleX: Double,
		scaleY: Double,
	) {}

	data class Disc(val x: Double, val y: Double, val radius: Double, val color: Color)

	/** Ordered filled circles; adapters can batch a whole trail under one graphics-state scope. */
	open fun drawDiscs(discs: List<Disc>) {
		for ((x, y, radius, color) in discs) {
			if (color.alpha > 0 && radius > 0.0) {
				drawArc(x, y, radius, 0, 360, color)
			}
		}
	}

	abstract fun drawArc(x: Double, y: Double, radius: Double, start: Int, end: Int, color: Color)

	abstract fun drawHollowArc(
		x: Double,
		y: Double,
		radius: Double,
		start: Int,
		end: Int,
		thickness: Double,
		color: Color,
	)
}
