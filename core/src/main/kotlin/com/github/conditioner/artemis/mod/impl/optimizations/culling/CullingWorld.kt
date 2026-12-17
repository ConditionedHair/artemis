package com.github.conditioner.artemis.mod.impl.optimizations.culling

/**
 * Block reads for occlusion tracing, implemented by each version. Called only on the culling
 * thread, one snapshot at a time, so an implementation may cache the current chunk. Reads race the
 * game thread: a stale or failed read must never be worse than reporting a block as transparent.
 */
interface CullingWorld {
	/** Selects the chunk for following [isOpaqueFullCube] calls. False when it is not loaded. */
	fun prepareChunk(chunkX: Int, chunkZ: Int): Boolean

	/** World coordinates inside the prepared chunk. False when no chunk is prepared, including after a failed read. */
	fun isOpaqueFullCube(x: Int, y: Int, z: Int): Boolean
}
