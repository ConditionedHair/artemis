package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import java.util.WeakHashMap

/**
 * Chunk building counts for 1.8.9's `ChunkRenderDispatcher`. Each dispatcher reads the settings
 * once, when it is built, and keeps that thread count for life: its buffer queue is fixed-size and
 * `stopChunkUpdates` must wait for exactly the buffers it created. Vanilla builds one dispatcher, in
 * `RenderGlobal`'s constructor, so a change applies after a game restart.
 */
internal object Minecraft189ChunkBuilding {
	private val threadsByDispatcher = WeakHashMap<Any, Int>()

	fun threads(dispatcher: Any): Int =
		synchronized(threadsByDispatcher) {
			threadsByDispatcher.getOrPut(dispatcher) {
				OptimizationsMod.instance?.chunkBuilderThreadCount ?: OptimizationsMod.VANILLA_CHUNK_BUILDER_THREADS
			}
		}

	fun buffers(dispatcher: Any): Int = threads(dispatcher) + OptimizationsMod.SPARE_CHUNK_BUILDER_BUFFERS

	/** RenderGlobal.setupTerrain: true keeps vanilla's synchronous rebuild of the camera's section. */
	fun rebuildNearbyNow(containsCamera: Boolean): Boolean =
		containsCamera && OptimizationsMod.instance?.asyncNearbyRebuildsActive != true
}
