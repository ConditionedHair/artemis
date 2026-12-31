package com.github.conditioner.artemis.mod.impl.volumetricclouds

class CloudDepth private constructor(val projection: FloatArray, val scale: Float, val offset: Float) {
	companion object {
		private const val DEPTH = 10
		private const val DEPTH_TRANSLATION = 14

		fun extend(world: FloatArray, farthest: Float): CloudDepth {
			val worldDepth = world[DEPTH].toDouble()
			val worldTranslation = world[DEPTH_TRANSLATION].toDouble()
			val nearest = worldTranslation / (worldDepth - 1.0)
			val range = farthest - nearest
			val depth = -(farthest + nearest) / range
			val translation = -2.0 * farthest * nearest / range
			val scale = worldTranslation / translation
			val shift = scale * depth - worldDepth
			val projection = world.copyOf()
			projection[DEPTH] = depth.toFloat()
			projection[DEPTH_TRANSLATION] = translation.toFloat()
			return CloudDepth(projection, scale.toFloat(), ((shift - scale + 1.0) / 2.0).toFloat())
		}
	}
}
