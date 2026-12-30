package com.github.conditioner.artemis.mod.impl.waveycapes

data class CapeMotion(
	val x: Double,
	val y: Double,
	val z: Double,
	val bodyYaw: Float,
	val bodyLean: Float,
	val inWater: Boolean,
)
