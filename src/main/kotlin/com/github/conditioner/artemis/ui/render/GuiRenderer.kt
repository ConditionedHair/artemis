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
		for (disc in discs) {
			if (disc.color.alpha > 0 && disc.radius > 0.0) {
				drawArc(disc.x, disc.y, disc.radius, 0, 360, disc.color)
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
