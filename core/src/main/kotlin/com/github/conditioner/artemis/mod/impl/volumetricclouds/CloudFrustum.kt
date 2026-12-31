package com.github.conditioner.artemis.mod.impl.volumetricclouds

internal class CloudFrustum(private val matrix: FloatArray) {
	fun shows(minX: Double, minY: Double, minZ: Double, maxX: Double, maxY: Double, maxZ: Double): Boolean {
		for (axis in 0..2) {
			if (outside(axis, 1f, minX, minY, minZ, maxX, maxY, maxZ)) return false
			if (outside(axis, -1f, minX, minY, minZ, maxX, maxY, maxZ)) return false
		}
		return true
	}

	private fun outside(
		axis: Int,
		side: Float,
		minX: Double,
		minY: Double,
		minZ: Double,
		maxX: Double,
		maxY: Double,
		maxZ: Double,
	): Boolean {
		val x = matrix[3] + side * matrix[axis]
		val y = matrix[7] + side * matrix[4 + axis]
		val z = matrix[11] + side * matrix[8 + axis]
		val w = matrix[15] + side * matrix[12 + axis]
		val farthestX = if (x > 0f) maxX else minX
		val farthestY = if (y > 0f) maxY else minY
		val farthestZ = if (z > 0f) maxZ else minZ
		return x * farthestX + y * farthestY + z * farthestZ + w < 0.0
	}
}
