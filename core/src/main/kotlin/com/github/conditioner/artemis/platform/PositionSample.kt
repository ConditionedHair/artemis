package com.github.conditioner.artemis.platform

data class PositionSample(
	val x: Double = 0.0,
	val y: Double = 0.0,
	val z: Double = 0.0,
	val yaw: Double = 0.0,
	val pitch: Double = 0.0,
	val dimension: Int = 0,
) {
	companion object {
		val PREVIEW = PositionSample(128.5, 64.0, -256.5, -135.0, 12.5)
	}
}
