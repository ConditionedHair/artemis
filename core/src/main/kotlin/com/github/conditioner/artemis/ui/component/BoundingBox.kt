package com.github.conditioner.artemis.ui.component


class BoundingBox(var x: Double = 0.0, var y: Double = 0.0, var width: Double = 0.0, var height: Double = 0.0)

internal data class Rect(val left: Double, val top: Double, val right: Double, val bottom: Double) {
	fun contains(x: Double, y: Double) = x >= left && y >= top && x < right && y < bottom

	fun intersect(other: Rect) =
		Rect(maxOf(left, other.left), maxOf(top, other.top), minOf(right, other.right), minOf(bottom, other.bottom))
}
