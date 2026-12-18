package com.github.conditioner.artemis.mod.impl.optimizations.culling

interface CullingWorld {
	fun prepareChunk(chunkX: Int, chunkZ: Int): Boolean

	fun isOpaqueFullCube(x: Int, y: Int, z: Int): Boolean
}
