package com.github.conditioner.artemis.ui.render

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
}

object Glyphs {
	private fun line(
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
		}
	}
}
