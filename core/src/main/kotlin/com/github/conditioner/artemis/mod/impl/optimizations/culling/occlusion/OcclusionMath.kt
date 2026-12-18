package com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion

import kotlin.math.sqrt

internal fun blockFloor(value: Double): Int {
	val truncated = value.toInt()
	return if (value < truncated) truncated - 1 else truncated
}

internal class Vec3d(var x: Double, var y: Double, var z: Double) {
	fun set(x: Double, y: Double, z: Double): Vec3d {
		this.x = x
		this.y = y
		this.z = z
		return this
	}

	fun setAdd(base: Vec3d, x: Double, y: Double, z: Double) {
		this.x = base.x + x
		this.y = base.y + y
		this.z = base.z + z
	}

	fun normalize(): Vec3d {
		val magnitude = sqrt(x * x + y * y + z * z)
		x /= magnitude
		y /= magnitude
		z /= magnitude
		return this
	}
}

internal interface DataProvider {
	fun prepareChunk(chunkX: Int, chunkZ: Int): Boolean

	fun isOpaqueFullCube(x: Int, y: Int, z: Int): Boolean

	fun cleanup() {}
}
