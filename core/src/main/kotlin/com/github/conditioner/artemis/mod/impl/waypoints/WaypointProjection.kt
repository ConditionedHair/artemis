package com.github.conditioner.artemis.mod.impl.waypoints

import com.github.conditioner.artemis.platform.CameraSample
import kotlin.math.hypot
import kotlin.math.sqrt

internal data class ScreenPoint(val x: Double, val y: Double, val unitsPerBlock: Double)

internal class WaypointProjection(
	private val camera: CameraSample,
	private val width: Double,
	private val height: Double,
) {
	private class ClipPoint(val x: Double, val y: Double, val w: Double)

	private val focalLength =
		sqrt((0..2).sumOf { column -> entry(1, column).let { it * it } }) * height / 2

	fun point(x: Double, y: Double, z: Double): ScreenPoint? {
		val clip = clip(x, y, z)
		if (clip.w < NEAR) return null
		return screen(clip).takeIf { it.x in 0.0..width && it.y in 0.0..height }
	}

	fun column(x: Double, bottom: Double, top: Double, z: Double, radius: Double): List<Pair<Double, Double>>? {
		var from = clip(x, bottom, z)
		var to = clip(x, top, z)
		if (from.w < NEAR && to.w < NEAR) return null
		if (from.w < NEAR) from = atNear(from, to) else if (to.w < NEAR) to = atNear(to, from)
		return ribbon(screen(from), screen(to), radius)
	}

	private fun ribbon(from: ScreenPoint, to: ScreenPoint, radius: Double): List<Pair<Double, Double>>? {
		val margin = maxOf(from.unitsPerBlock, to.unitsPerBlock) * radius + 1.0
		var start = 0.0
		var end = 1.0
		fun keepInside(origin: Double, delta: Double, limit: Double) {
			if (delta == 0.0) {
				if (origin !in -margin..limit + margin) end = -1.0
				return
			}
			val first = (-margin - origin) / delta
			val second = (limit + margin - origin) / delta
			start = maxOf(start, minOf(first, second))
			end = minOf(end, maxOf(first, second))
		}
		val dx = to.x - from.x
		val dy = to.y - from.y
		keepInside(from.x, dx, width)
		keepInside(from.y, dy, height)
		val length = hypot(dx, dy)
		if (start >= end || length < SHORTEST_RIBBON) return null
		return listOf(start, end).flatMap { amount ->
			val units = from.unitsPerBlock + (to.unitsPerBlock - from.unitsPerBlock) * amount
			val half = maxOf(units * radius, THINNEST_HALF_WIDTH)
			val x = from.x + dx * amount
			val y = from.y + dy * amount
			val sideX = -dy / length * half
			val sideY = dx / length * half
			listOf(x + sideX to y + sideY, x - sideX to y - sideY)
		}
	}

	private fun entry(row: Int, column: Int) = camera.matrix[column * 4 + row].toDouble()

	private fun clip(x: Double, y: Double, z: Double): ClipPoint {
		val dx = x - camera.x
		val dy = y - camera.y
		val dz = z - camera.z
		fun row(index: Int) = entry(index, 0) * dx + entry(index, 1) * dy + entry(index, 2) * dz + entry(index, 3)
		return ClipPoint(row(0), row(1), row(3))
	}

	private fun atNear(behind: ClipPoint, ahead: ClipPoint): ClipPoint {
		val amount = (NEAR - behind.w) / (ahead.w - behind.w)
		return ClipPoint(
			behind.x + (ahead.x - behind.x) * amount,
			behind.y + (ahead.y - behind.y) * amount,
			NEAR,
		)
	}

	private fun screen(clip: ClipPoint) =
		ScreenPoint(
			(clip.x / clip.w + 1) * width / 2,
			(1 - clip.y / clip.w) * height / 2,
			focalLength / clip.w,
		)

	private companion object {
		const val NEAR = 0.05
		const val SHORTEST_RIBBON = 0.01
		const val THINNEST_HALF_WIDTH = 0.5
	}
}
