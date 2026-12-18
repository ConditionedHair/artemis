package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import java.util.WeakHashMap

internal object Minecraft189ChunkBuilding {
	private val threadsByDispatcher = WeakHashMap<Any, Int>()

	fun threads(dispatcher: Any): Int =
		synchronized(threadsByDispatcher) {
			threadsByDispatcher.getOrPut(dispatcher) {
				OptimizationsMod.instance?.chunkBuilderThreadCount ?: OptimizationsMod.VANILLA_CHUNK_BUILDER_THREADS
			}
		}

	fun buffers(dispatcher: Any): Int = threads(dispatcher) + OptimizationsMod.SPARE_CHUNK_BUILDER_BUFFERS

	fun rebuildNearbyNow(containsCamera: Boolean): Boolean =
		containsCamera && OptimizationsMod.instance?.asyncNearbyRebuildsActive != true
}
