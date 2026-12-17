// Ported from LogisticsCraft/OcclusionCulling at b3b6fdd73e05b179b8579b0a6205463c26f4285c (MIT).
// License: META-INF/licenses/OcclusionCulling-LICENSE.txt
package com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion

import kotlin.math.sqrt

/** Block coordinate of [value]. Unlike `kotlin.math.floor`, out-of-range values saturate like a JVM cast. */
internal fun blockFloor(value: Double): Int {
	val truncated = value.toInt()
	return if (value < truncated) truncated - 1 else truncated
}

/** A mutable point, reused by the tracer to avoid allocating per ray. */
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

/** Block reads for the tracer. */
internal interface DataProvider {
	/** True when the chunk is ready. Repeated calls for the same chunk must not reload it. */
	fun prepareChunk(chunkX: Int, chunkZ: Int): Boolean

	/** World coordinates inside the prepared chunk. */
	fun isOpaqueFullCube(x: Int, y: Int, z: Int): Boolean

	fun cleanup() {}
}
