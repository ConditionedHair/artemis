package com.github.conditioner.artemis.mod.impl.volumetricclouds

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

internal object CloudNoise {
	private const val DETAIL_SCALE = 1.0 / 135.0
	private const val REGION_SCALE = 1.0 / 1100.0
	private const val OCTAVES = 4
	private const val PERSISTENCE = 0.58
	private const val DETAIL_WEIGHT = 0.8
	private const val REGION_WEIGHT = 0.35
	private const val CONTRAST = 1.9
	private const val DIRECTIONS = 256

	private const val REGION_SEED = 97
	private const val HASH_X = 0x27D4EB2F
	private const val HASH_Z = 0x165667B1
	private const val HASH_SEED = -0x61C88647

	private val directionX = DoubleArray(DIRECTIONS) { cos(it * 2.0 * PI / DIRECTIONS) }
	private val directionZ = DoubleArray(DIRECTIONS) { sin(it * 2.0 * PI / DIRECTIONS) }

	fun density(x: Double, z: Double, coverage: Float): Float {
		var detail = 0.0
		var frequency = DETAIL_SCALE
		var weight = 1.0
		for (octave in 0 until OCTAVES) {
			detail += gradient(x * frequency, z * frequency, octave) * weight
			frequency *= 2.0
			weight *= PERSISTENCE
		}
		val region = gradient(x * REGION_SCALE, z * REGION_SCALE, REGION_SEED)
		val value = 0.5 + detail * DETAIL_WEIGHT + region * REGION_WEIGHT
		return ((value - (1.0 - coverage)) * CONTRAST).coerceIn(0.0, 1.0).toFloat()
	}

	fun random(x: Int, z: Int, seed: Int): Float = (hash(x, z, seed) ushr 8) / (1 shl 24).toFloat()

	private fun gradient(x: Double, z: Double, seed: Int): Double {
		val left = floor(x)
		val top = floor(z)
		val cellX = left.toInt()
		val cellZ = top.toInt()
		val acrossX = x - left
		val acrossZ = z - top
		val blendX = ease(acrossX)
		val near =
			mix(
				corner(cellX, cellZ, seed, acrossX, acrossZ),
				corner(cellX + 1, cellZ, seed, acrossX - 1.0, acrossZ),
				blendX,
			)
		val far =
			mix(
				corner(cellX, cellZ + 1, seed, acrossX, acrossZ - 1.0),
				corner(cellX + 1, cellZ + 1, seed, acrossX - 1.0, acrossZ - 1.0),
				blendX,
			)
		return mix(near, far, ease(acrossZ))
	}

	private fun corner(cellX: Int, cellZ: Int, seed: Int, x: Double, z: Double): Double {
		val direction = hash(cellX, cellZ, seed) ushr 24
		return directionX[direction] * x + directionZ[direction] * z
	}

	private fun hash(x: Int, z: Int, seed: Int): Int {
		var value = x * HASH_X xor z * HASH_Z xor seed * HASH_SEED
		value = (value xor (value ushr 15)) * -0x7A143589
		value = (value xor (value ushr 13)) * -0x3D4D51C3
		return value xor (value ushr 16)
	}

	private fun ease(value: Double) = value * value * value * (value * (value * 6.0 - 15.0) + 10.0)

	private fun mix(from: Double, to: Double, amount: Double) = from + (to - from) * amount
}
