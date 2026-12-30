package com.github.conditioner.artemis.ui.render

import java.awt.Color

object BladeMark {
	const val GRID = 48.0
	const val CENTER_X = 24.0
	const val APEX_Y = 3.0
	const val FOOT_Y = 45.0

	private const val STEPS = 64
	private const val FOOT_REACH = 18.0
	private const val LEFT = -1.0
	private const val RIGHT = 1.0
	private val SIDES = listOf(LEFT, RIGHT)
	private val outerCurve = curve(12.0 to 13.0, 18.0 to 27.0)
	private val innerCurve = curve(9.0 to 17.0, 14.0 to 30.0)
	private val compactOuterCurve = curve(14.0 to 12.0, 20.0 to 27.0, 2.0, 20.0 to 46.0)
	private val compactInnerCurve = curve(5.0 to 20.0, 13.0 to 33.0, 2.0, 20.0 to 46.0)

	class Placement(
		private val x: Double,
		private val y: Double,
		private val scale: Double,
		private val openness: Double = 1.0,
	) {
		fun x(markX: Double) = x + (markX - CENTER_X) * scale * openness

		fun y(markY: Double) = y + markY * scale
	}

	fun draw(renderer: GuiRenderer, placement: Placement, color: Color, hairline: Double = 0.0) =
		drawBlades(renderer, outerCurve, innerCurve, placement, color, hairline)

	fun drawCompact(renderer: GuiRenderer, placement: Placement, color: Color) =
		drawBlades(renderer, compactOuterCurve, compactInnerCurve, placement, color, 0.0)

	private fun drawBlades(
		renderer: GuiRenderer,
		outerCurve: List<Pair<Double, Double>>,
		innerCurve: List<Pair<Double, Double>>,
		placement: Placement,
		color: Color,
		hairline: Double,
	) {
		for (side in SIDES) {
			val outer = placed(outerCurve, placement, side)
			val inner = placed(innerCurve, placement, side)
			renderer.drawTriangleStrip(outer.zip(inner).flatMap { (out, into) -> listOf(out, into) }, color)
			renderer.drawSmoothEdge(outer, color, hairline)
			renderer.drawSmoothEdge(inner, color, hairline)
		}
	}

	fun drawOpening(renderer: GuiRenderer, placement: Placement, color: Color) {
		val left = placed(innerCurve, placement, LEFT)
		val right = placed(innerCurve, placement, RIGHT)
		renderer.drawTriangleStrip(left.zip(right).flatMap { (from, to) -> listOf(from, to) }, color)
	}

	fun drawSurround(renderer: GuiRenderer, placement: Placement, width: Double, height: Double, color: Color) {
		val top = placement.y(APEX_Y)
		val bottom = placement.y(FOOT_Y)
		if (top > 0.0) renderer.drawRectangle(0.0, 0.0, width, top, color)
		if (bottom < height) renderer.drawRectangle(0.0, bottom, width, height - bottom, color)
		for ((side, edge) in listOf(LEFT to 0.0, RIGHT to width)) {
			val inner = placed(innerCurve, placement, side)
			renderer.drawTriangleStrip(
				inner.flatMap { (x, y) -> listOf((if (side == LEFT) maxOf(x, edge) else minOf(x, edge)) to y, edge to y) },
				color,
			)
		}
	}

	private fun placed(curve: List<Pair<Double, Double>>, placement: Placement, side: Double) =
		curve.map { (reach, y) -> placement.x(CENTER_X + reach * side) to placement.y(y) }

	private fun curve(
		first: Pair<Double, Double>,
		second: Pair<Double, Double>,
		apexY: Double = APEX_Y,
		foot: Pair<Double, Double> = FOOT_REACH to FOOT_Y,
	) = (0..STEPS).map { step ->
		val t = step.toDouble() / STEPS
		val rest = 1 - t
		fun along(start: Double, a: Double, b: Double, end: Double) =
			rest * rest * rest * start + 3 * rest * rest * t * a + 3 * rest * t * t * b + t * t * t * end
		along(0.0, first.first, second.first, foot.first) to along(apexY, first.second, second.second, foot.second)
	}
}
