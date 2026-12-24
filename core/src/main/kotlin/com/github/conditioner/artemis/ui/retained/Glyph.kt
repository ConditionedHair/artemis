package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.Color
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class GlyphShape {
	CLOSE,
	BACK,
	SEARCH,
	SLIDERS,
	GRID,
	SNAP,
	RESET,
	CHEVRON,
	GLOBE,
	PERSON,
	LOCK,
	UNLOCK,
	CHECK,
	PLAY,
	UP,
	DOWN,
}

object Glyphs {
	fun line(
		renderer: GuiRenderer,
		x1: Double,
		y1: Double,
		x2: Double,
		y2: Double,
		thickness: Double,
		color: Color,
	) {
		val length = hypot(x2 - x1, y2 - y1)
		if (length <= 0.0) return
		val nx = -(y2 - y1) / length * thickness / 2
		val ny = (x2 - x1) / length * thickness / 2
		renderer.drawTriangle(x1 + nx, y1 + ny, x2 + nx, y2 + ny, x2 - nx, y2 - ny, color)
		renderer.drawTriangle(x1 + nx, y1 + ny, x2 - nx, y2 - ny, x1 - nx, y1 - ny, color)
	}

	private fun arc(
		renderer: GuiRenderer,
		cx: Double,
		cy: Double,
		radius: Double,
		from: Double,
		to: Double,
		thickness: Double,
		color: Color,
	) {
		val steps = 14
		for (step in 0 until steps) {
			val a = Math.toRadians(from + (to - from) * step / steps)
			val b = Math.toRadians(from + (to - from) * (step + 1) / steps)
			line(renderer, cx + cos(a) * radius, cy + sin(a) * radius, cx + cos(b) * radius, cy + sin(b) * radius, thickness, color)
		}
	}

	private fun lockBody(line: (Double, Double, Double, Double) -> Unit) {
		line(3.0, 7.5, 13.0, 7.5)
		line(3.0, 13.5, 13.0, 13.5)
		line(3.5, 7.5, 3.5, 13.5)
		line(12.5, 7.5, 12.5, 13.5)
	}

	fun draw(renderer: GuiRenderer, shape: GlyphShape, x: Double, y: Double, size: Double, color: Color) {
		val u = size / 16.0
		val stroke = maxOf(1.4 * u, 0.5)
		fun l(ax: Double, ay: Double, bx: Double, by: Double) =
			line(renderer, x + ax * u, y + ay * u, x + bx * u, y + by * u, stroke, color)
		when (shape) {
			GlyphShape.CLOSE -> {
				l(4.0, 4.0, 12.0, 12.0)
				l(12.0, 4.0, 4.0, 12.0)
			}
			GlyphShape.BACK -> {
				l(10.0, 3.5, 5.5, 8.0)
				l(5.5, 8.0, 10.0, 12.5)
			}
			GlyphShape.CHEVRON -> {
				l(6.0, 3.5, 10.5, 8.0)
				l(10.5, 8.0, 6.0, 12.5)
			}
			GlyphShape.SEARCH -> {
				arc(renderer, x + 7 * u, y + 7 * u, 4.5 * u, 0.0, 360.0, stroke, color)
				l(10.5, 10.5, 13.5, 13.5)
			}
			GlyphShape.SLIDERS -> {
				l(2.5, 5.0, 13.5, 5.0)
				l(2.5, 11.0, 13.5, 11.0)
				renderer.drawDiscs(listOf(GuiRenderer.Disc(x + 10 * u, y + 5 * u, 2.2 * u, color), GuiRenderer.Disc(x + 6 * u, y + 11 * u, 2.2 * u, color)))
			}
			GlyphShape.GRID -> {
				for (row in 0..1) for (column in 0..1) {
					renderer.drawRoundedRectangle(x + (2.5 + column * 6.0) * u, y + (2.5 + row * 6.0) * u, 5 * u, 5 * u, 1.2 * u, color)
				}
			}
			GlyphShape.SNAP -> {
				l(4.0, 2.5, 4.0, 8.0)
				l(12.0, 2.5, 12.0, 8.0)
				arc(renderer, x + 8 * u, y + 8 * u, 4 * u, 0.0, 180.0, stroke, color)
				l(2.5, 5.0, 5.5, 5.0)
				l(10.5, 5.0, 13.5, 5.0)
			}
			GlyphShape.RESET -> {
				arc(renderer, x + 8 * u, y + 8.5 * u, 5 * u, 200.0, 470.0, stroke, color)
				l(2.8, 3.5, 3.2, 7.2)
				l(3.2, 7.2, 6.8, 6.6)
			}
			GlyphShape.GLOBE -> {
				arc(renderer, x + 8 * u, y + 8 * u, 6 * u, 0.0, 360.0, stroke, color)
				l(2.0, 8.0, 14.0, 8.0)
				for (side in listOf(-1.0, 1.0)) {
					val meridian = listOf(0.0 to 2.0, 1.5 to 4.0, 2.4 to 6.0, 2.6 to 8.0, 2.4 to 10.0, 1.5 to 12.0, 0.0 to 14.0)
					meridian.zipWithNext { (fromX, fromY), (toX, toY) -> l(8 + side * fromX, fromY, 8 + side * toX, toY) }
				}
			}
			GlyphShape.PERSON -> {
				renderer.drawDiscs(listOf(GuiRenderer.Disc(x + 8 * u, y + 3.6 * u, 1.3 * u, color)))
				l(3.0, 6.2, 8.0, 7.2)
				l(8.0, 7.2, 13.0, 6.2)
				l(8.0, 7.2, 8.0, 10.2)
				l(8.0, 10.2, 5.8, 14.0)
				l(8.0, 10.2, 10.2, 14.0)
			}
			GlyphShape.LOCK -> {
				lockBody(::l)
				arc(renderer, x + 8 * u, y + 5 * u, 2.5 * u, 180.0, 360.0, stroke, color)
				l(5.5, 5.0, 5.5, 7.5)
				l(10.5, 5.0, 10.5, 7.5)
			}
			GlyphShape.UNLOCK -> {
				lockBody(::l)
				arc(renderer, x + 8 * u, y + 4.5 * u, 2.5 * u, 180.0, 336.0, stroke, color)
				l(5.5, 4.5, 5.5, 7.5)
			}
			GlyphShape.CHECK -> {
				l(3.5, 8.5, 6.5, 11.5)
				l(6.5, 11.5, 12.5, 4.5)
			}
			GlyphShape.PLAY ->
				renderer.drawTriangle(x + 4.5 * u, y + 2.5 * u, x + 13.5 * u, y + 8 * u, x + 4.5 * u, y + 13.5 * u, color)
			GlyphShape.UP -> {
				l(3.5, 10.0, 8.0, 5.5)
				l(8.0, 5.5, 12.5, 10.0)
			}
			GlyphShape.DOWN -> {
				l(3.5, 6.0, 8.0, 10.5)
				l(8.0, 10.5, 12.5, 6.0)
			}
		}
	}
}

class Glyph(var shape: GlyphShape, var size: Double = 10.0) : Element() {
	var color = Theme.text

	override fun intrinsicSize(renderer: GuiRenderer) = size to size

	override fun draw(renderer: GuiRenderer) {
		Glyphs.draw(renderer, shape, left, top, minOf(right - left, bottom - top), color)
	}
}

class Paragraph(text: String = "", var scale: Double = 0.75, var maxLines: Int = 2) : Element() {
	var text = text
	var color = Theme.muted
	var lineHeight = 1.25

	private fun lines(renderer: GuiRenderer, width: Double): List<String> {
		val limit = width / scale
		val result = mutableListOf<String>()
		var current = ""
		for (word in text.split(' ')) {
			val candidate = if (current.isEmpty()) word else "$current $word"
			if (renderer.stringWidth(candidate) <= limit || current.isEmpty()) {
				current = candidate
			} else {
				result.add(current)
				current = word
			}
		}
		if (current.isNotEmpty()) result.add(current)
		if (result.size > maxLines) {
			val kept = result.take(maxLines).toMutableList()
			kept[maxLines - 1] = renderer.fitText(kept[maxLines - 1] + "...", limit)
			return kept
		}
		return result
	}

	override fun intrinsicSize(renderer: GuiRenderer): Pair<Double, Double> {
		val width = if (width > 0) width else renderer.stringWidth(text) * scale
		return width to lines(renderer, width).size.coerceAtLeast(1) * renderer.fontHeight * scale * lineHeight
	}

	override fun draw(renderer: GuiRenderer) {
		lines(renderer, measuredWidth).forEachIndexed { index, line ->
			renderer.drawString(
				line,
				left,
				top + index * renderer.fontHeight * scale * lineHeight * worldScaleY,
				scale * worldScaleX,
				scale * worldScaleY,
				color,
			)
		}
	}
}
