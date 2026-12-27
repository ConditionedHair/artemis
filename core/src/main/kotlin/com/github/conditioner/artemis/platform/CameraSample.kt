package com.github.conditioner.artemis.platform

class CameraSample(
	val x: Double,
	val y: Double,
	val z: Double,
	val matrix: FloatArray,
) {
	init {
		require(matrix.size == 16) { "A camera matrix has 16 values" }
	}
}
