package com.github.conditioner.artemis.util

object Maths {
	fun round(value: Double): Int = Math.round(value).toInt()

	fun clamp(value: Double, minimum: Double, maximum: Double): Double =
		value.coerceAtMost(maximum).coerceAtLeast(minimum)

	fun clampPosition(
		position: Double,
		extent: Double,
		minimum: Double,
		maximum: Double,
	): Double = ((position + extent).coerceAtMost(maximum) - extent).coerceAtLeast(minimum)
}
