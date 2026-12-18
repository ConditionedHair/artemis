package com.github.conditioner.artemis.mod.impl.optimizations.terrain.render

import java.nio.ByteBuffer

object RegionVertices {
	fun copyRegionRelative(
		source: ByteBuffer,
		target: ByteBuffer,
		stride: Int,
		offsetX: Float,
		offsetY: Float,
		offsetZ: Float,
	) {
		require(stride >= POSITION_BYTES) { "A $stride-byte vertex cannot hold a position" }
		val bytes = source.remaining()
		require(bytes % stride == 0) { "$bytes bytes are not whole $stride-byte vertices" }
		require(source.order() == target.order()) { "Source and target byte orders differ" }
		require(target.capacity() >= bytes) { "Target holds ${target.capacity()} of $bytes bytes" }
		target.clear()
		target.put(source.duplicate().order(source.order()))
		target.flip()
		var base = 0
		while (base < bytes) {
			target.putFloat(base, target.getFloat(base) + offsetX)
			target.putFloat(base + 4, target.getFloat(base + 4) + offsetY)
			target.putFloat(base + 8, target.getFloat(base + 8) + offsetZ)
			base += stride
		}
	}

	private const val POSITION_BYTES = 12
}
