package com.github.conditioner.artemis.util

object Maths {
	@JvmStatic fun round(value: Double): Int = Math.round(value).toInt()

	@JvmStatic
	fun clamp(value: Double, minimum: Double, maximum: Double): Double =
		value.coerceAtMost(maximum).coerceAtLeast(minimum)

	@JvmStatic
	fun clampPosition(
		position: Double,
		extent: Double,
		minimum: Double,
		maximum: Double,
	): Double = ((position + extent).coerceAtMost(maximum) - extent).coerceAtLeast(minimum)

	@JvmStatic
	fun isInBounds(value: Double, minimum: Double, maximum: Double): Boolean =
		value in minimum..maximum
}
