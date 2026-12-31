package com.github.conditioner.artemis.mod.impl.volumetricclouds

data class CloudShape(val coverage: Float, val thickness: Float, val spacing: Float) {
	val lowest: Float
		get() = -thickness * BASE_DEPTH - PUFF_HALF_HEIGHT * LARGEST_SWELL - STAGGER

	val highest: Float
		get() = thickness + PUFF_HALF_HEIGHT * LARGEST_SWELL + STAGGER

	val middle: Float
		get() = (lowest + highest) / 2f

	companion object {
		const val PUFF_HALF_WIDTH = 8f
		const val PUFF_HALF_HEIGHT = 4f
		const val SWELL = 0.25f
		const val LARGEST_SWELL = 1f + SWELL
		const val BASE_DEPTH = 0.18f
		const val STAGGER = 2.5f
	}
}
