package com.github.conditioner.artemis.ui.render

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

abstract class ShapeMesh {
	protected abstract val pixel: Double

	protected abstract fun vertices(
		ax: Double,
		ay: Double,
		aCover: Double,
		bx: Double,
		by: Double,
		bCover: Double,
		cx: Double,
		cy: Double,
		cCover: Double,
	)

	open fun rectangle(x: Double, y: Double, width: Double, height: Double) {
		solid(x, y, x, y + height, x + width, y + height)
		solid(x, y, x + width, y + height, x + width, y)
	}

	fun visibleRectangle(x: Double, y: Double, width: Double, height: Double) {
		val thinAcross = width < pixel
		val thinDown = height < pixel
		rectangle(
			if (thinAcross) onPixel(x + width / 2) else x,
			if (thinDown) onPixel(y + height / 2) else y,
			if (thinAcross) pixel else width,
			if (thinDown) pixel else height,
		)
	}

	private fun onPixel(position: Double) = floor(position / pixel) * pixel

	fun triangle(ax: Double, ay: Double, bx: Double, by: Double, cx: Double, cy: Double) {
		solid(ax, ay, bx, by, cx, cy)
		val turn = if ((bx - ax) * (cy - ay) - (by - ay) * (cx - ax) > 0.0) 1.0 else -1.0
		fringe(ax, ay, bx, by, turn)
		fringe(bx, by, cx, cy, turn)
		fringe(cx, cy, ax, ay, turn)
	}

	private fun fringe(ax: Double, ay: Double, bx: Double, by: Double, turn: Double) {
		val length = hypot(bx - ax, by - ay)
		if (length <= 0.0) return
		val outX = (by - ay) / length * turn * pixel / 2
		val outY = -(bx - ax) / length * turn * pixel / 2
		band(ax, ay, bx, by, 0.5, ax + outX, ay + outY, bx + outX, by + outY)
	}

	fun line(ax: Double, ay: Double, bx: Double, by: Double, thickness: Double) {
		val length = hypot(bx - ax, by - ay)
		if (length <= 0.0) return
		val normalX = -(by - ay) / length
		val normalY = (bx - ax) / length
		val core = maxOf(0.0, (thickness - pixel) / 2)
		val reach = (thickness + pixel) / 2
		val cover = minOf(1.0, thickness / pixel)
		fun across(from: Double, fromCover: Double, to: Double, toCover: Double) =
			band(
				ax + normalX * from, ay + normalY * from, bx + normalX * from, by + normalY * from, fromCover,
				ax + normalX * to, ay + normalY * to, bx + normalX * to, by + normalY * to, toCover,
			)
		if (core > 0.0) across(-core, cover, core, cover)
		across(core, cover, reach, 0.0)
		across(-core, cover, -reach, 0.0)
	}

	fun roundedRectangle(x: Double, y: Double, width: Double, height: Double, radius: Double) {
		val steps = ceil(radius * CORNER_STEPS_PER_UNIT).toInt().coerceIn(FEWEST_CORNER_STEPS, MOST_CORNER_STEPS)
		val quarter = quarters[steps]
		val inner = radius - minOf(pixel, width, height) / 2
		val outer = radius + pixel / 2
		val cover = minOf(1.0, width / pixel) * minOf(1.0, height / pixel)
		val middleX = x + width / 2
		val middleY = y + height / 2
		var lastCentreX = x + radius
		var lastCentreY = y + radius
		var lastX = 0.0
		var lastY = -1.0
		fun advance(centreX: Double, centreY: Double, nextX: Double, nextY: Double) {
			val fromX = lastCentreX + lastX * inner
			val fromY = lastCentreY + lastY * inner
			val toX = centreX + nextX * inner
			val toY = centreY + nextY * inner
			vertices(middleX, middleY, cover, fromX, fromY, cover, toX, toY, cover)
			band(
				fromX, fromY, toX, toY, cover,
				lastCentreX + lastX * outer, lastCentreY + lastY * outer, centreX + nextX * outer, centreY + nextY * outer,
			)
			lastCentreX = centreX
			lastCentreY = centreY
			lastX = nextX
			lastY = nextY
		}
		for (corner in 0 until 4) {
			val centreX = if (corner < 2) x + radius else x + width - radius
			val centreY = if (corner == 0 || corner == 3) y + radius else y + height - radius
			for (step in 0..steps) {
				val across = quarter[step * 2]
				val along = quarter[step * 2 + 1]
				when (corner) {
					0 -> advance(centreX, centreY, -across, -along)
					1 -> advance(centreX, centreY, -along, across)
					2 -> advance(centreX, centreY, across, along)
					else -> advance(centreX, centreY, along, -across)
				}
			}
		}
		advance(x + radius, y + radius, 0.0, -1.0)
	}

	fun disc(x: Double, y: Double, radius: Double) {
		val fewest = if (radius < TINY_DISC_RADIUS) TINY_DISC_STEPS else FEWEST_DISC_STEPS
		val steps = ceil(radius * DISC_STEPS_PER_UNIT).toInt().coerceIn(fewest, MOST_DISC_STEPS)
		val circle = circles[steps]
		val inner = maxOf(0.0, radius - pixel / 2)
		val outer = radius + pixel / 2
		val cover = minOf(1.0, radius * 2 / pixel)
		for (step in 1..steps) {
			val lastX = circle[step * 2 - 2]
			val lastY = circle[step * 2 - 1]
			val nextX = circle[step * 2]
			val nextY = circle[step * 2 + 1]
			if (inner > 0.0) {
				vertices(
					x, y, cover,
					x + lastX * inner, y + lastY * inner, cover,
					x + nextX * inner, y + nextY * inner, cover,
				)
			}
			band(
				x + lastX * inner, y + lastY * inner, x + nextX * inner, y + nextY * inner, cover,
				x + lastX * outer, y + lastY * outer, x + nextX * outer, y + nextY * outer,
			)
		}
	}

	fun strip(points: List<Pair<Double, Double>>) {
		for (index in 2 until points.size) {
			val (ax, ay) = points[index - 2]
			val (bx, by) = points[index - 1]
			val (cx, cy) = points[index]
			solid(ax, ay, bx, by, cx, cy)
		}
	}

	private fun solid(ax: Double, ay: Double, bx: Double, by: Double, cx: Double, cy: Double) =
		vertices(ax, ay, 1.0, bx, by, 1.0, cx, cy, 1.0)

	private fun band(
		ax: Double,
		ay: Double,
		bx: Double,
		by: Double,
		cover: Double,
		farAx: Double,
		farAy: Double,
		farBx: Double,
		farBy: Double,
		farCover: Double = 0.0,
	) {
		vertices(ax, ay, cover, bx, by, cover, farBx, farBy, farCover)
		vertices(ax, ay, cover, farBx, farBy, farCover, farAx, farAy, farCover)
	}

	private companion object {
		const val FEWEST_CORNER_STEPS = 4
		const val MOST_CORNER_STEPS = 25
		const val CORNER_STEPS_PER_UNIT = 1.6
		const val TINY_DISC_RADIUS = 0.8
		const val TINY_DISC_STEPS = 8
		const val FEWEST_DISC_STEPS = 16
		const val MOST_DISC_STEPS = 100
		const val DISC_STEPS_PER_UNIT = 6.4

		val quarters = Array(MOST_CORNER_STEPS + 1) { steps -> arc(PI / 2, steps) }
		val circles = Array(MOST_DISC_STEPS + 1) { steps -> arc(PI * 2, steps) }

		fun arc(sweep: Double, steps: Int) =
			DoubleArray((steps + 1) * 2) { index ->
				val angle = sweep * (index / 2) / steps.coerceAtLeast(1)
				if (index % 2 == 0) sin(angle) else cos(angle)
			}
	}
}
