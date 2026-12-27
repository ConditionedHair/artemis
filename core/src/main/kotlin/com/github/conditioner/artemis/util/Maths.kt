package com.github.conditioner.artemis.util

object Maths {
	fun clampPosition(
		position: Double,
		extent: Double,
		minimum: Double,
		maximum: Double,
	): Double = ((position + extent).coerceAtMost(maximum) - extent).coerceAtLeast(minimum)
}
