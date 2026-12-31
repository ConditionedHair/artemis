package com.github.conditioner.artemis.mod.impl.volumetricclouds

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal class CloudLight(scene: CloudScene, shading: Float, glow: Boolean) {
	private val elevation = cos(scene.sunAngle)
	private val sunlit = elevation > MOONLIT_ELEVATION
	private val dusk = smooth(1f - abs(elevation - DUSK_ELEVATION) / DUSK_SPREAD)
	private val side = if (sunlit) 1f else -1f

	val directionX = -sin(scene.sunAngle) * side
	val directionY = elevation * side

	val top = floatArrayOf(scene.red, scene.green, scene.blue).tinted(DUSK_TINT, dusk * DUSK_STRENGTH)
	val underside = top.tinted(SHADOW_TINT, shading)
	val glowColor = if (sunlit) DAY_GLOW.tinted(DUSK_GLOW, dusk) else MOON_GLOW

	val glowStrength =
		when {
			!glow -> 0f
			sunlit -> smooth((elevation - MOONLIT_ELEVATION) / GLOW_FADE) * (DAY_SHINE + DUSK_SHINE * dusk) * top.max()
			else -> smooth((MOONLIT_ELEVATION - elevation) / GLOW_FADE) * MOON_SHINE
		}

	private fun FloatArray.tinted(tint: FloatArray, amount: Float) =
		FloatArray(size) { this[it] * (1f + (tint[it] - 1f) * amount) }

	private fun FloatArray.max(): Float = maxOf(this[0], this[1], this[2])

	private fun smooth(value: Float): Float = value.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

	private companion object {
		const val MOONLIT_ELEVATION = -0.1f
		const val DUSK_ELEVATION = 0.02f
		const val DUSK_SPREAD = 0.4f
		const val DUSK_STRENGTH = 0.75f
		const val GLOW_FADE = 0.15f
		const val DAY_SHINE = 0.3f
		const val DUSK_SHINE = 0.6f
		const val MOON_SHINE = 0.6f

		val DUSK_TINT = floatArrayOf(1.05f, 0.76f, 0.62f)
		val SHADOW_TINT = floatArrayOf(0.5f, 0.6f, 0.76f)
		val DAY_GLOW = floatArrayOf(1f, 0.96f, 0.86f)
		val DUSK_GLOW = floatArrayOf(1f, 0.6f, 0.34f)
		val MOON_GLOW = floatArrayOf(0.2f, 0.25f, 0.36f)
	}
}
