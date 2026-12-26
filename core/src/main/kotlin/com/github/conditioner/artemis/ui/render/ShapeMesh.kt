package com.github.conditioner.artemis.ui.render

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

abstract class ShapeMesh {
	abstract fun triangle(ax: Double, ay: Double, bx: Double, by: Double, cx: Double, cy: Double)

	open fun rectangle(x: Double, y: Double, width: Double, height: Double) {
		triangle(x, y, x, y + height, x + width, y + height)
		triangle(x, y, x + width, y + height, x + width, y)
	}

	fun roundedRectangle(x: Double, y: Double, width: Double, height: Double, radius: Double) {
		val steps = ceil(radius * CORNER_STEPS_PER_UNIT).toInt().coerceIn(FEWEST_CORNER_STEPS, MOST_CORNER_STEPS)
		val quarter = quarters[steps]
		val middleX = x + width / 2
		val middleY = y + height / 2
		val firstX = x + radius
		var lastX = firstX
		var lastY = y
		for (corner in 0 until 4) {
			val centreX = if (corner < 2) x + radius else x + width - radius
			val centreY = if (corner == 0 || corner == 3) y + radius else y + height - radius
			for (step in 0..steps) {
				val across = quarter[step * 2] * radius
				val along = quarter[step * 2 + 1] * radius
				val nextX =
					centreX + when (corner) {
						0 -> -across
						1 -> -along
						2 -> across
						else -> along
					}
				val nextY =
					centreY + when (corner) {
						0 -> -along
						1 -> across
						2 -> along
						else -> -across
					}
				triangle(middleX, middleY, lastX, lastY, nextX, nextY)
				lastX = nextX
				lastY = nextY
			}
		}
		triangle(middleX, middleY, lastX, lastY, firstX, y)
	}

	fun disc(x: Double, y: Double, radius: Double) {
		val fewest = if (radius < TINY_DISC_RADIUS) TINY_DISC_STEPS else FEWEST_DISC_STEPS
		val steps = ceil(radius * DISC_STEPS_PER_UNIT).toInt().coerceIn(fewest, MOST_DISC_STEPS)
		val circle = circles[steps]
		var lastX = x + circle[0] * radius
		var lastY = y + circle[1] * radius
		for (step in 1..steps) {
			val nextX = x + circle[step * 2] * radius
			val nextY = y + circle[step * 2 + 1] * radius
			triangle(x, y, lastX, lastY, nextX, nextY)
			lastX = nextX
			lastY = nextY
		}
	}

	fun strip(points: List<Pair<Double, Double>>) {
		for (index in 2 until points.size) {
			val (ax, ay) = points[index - 2]
			val (bx, by) = points[index - 1]
			val (cx, cy) = points[index]
			triangle(ax, ay, bx, by, cx, cy)
		}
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
