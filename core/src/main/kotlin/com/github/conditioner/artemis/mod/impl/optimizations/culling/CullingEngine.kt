package com.github.conditioner.artemis.mod.impl.optimizations.culling

import com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion.DataProvider
import com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion.OcclusionCullingInstance
import com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion.Vec3d
import com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion.blockFloor
import java.util.Collections
import java.util.IdentityHashMap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Version-agnostic occlusion culling. The render thread offers a [CullingSnapshot] whenever
 * [wantsSnapshot] is true; a daemon thread traces it and publishes the hidden handles, which the
 * render gates read through [isCulled]. Every failure path leaves objects visible.
 */
object CullingEngine {
	/** Shortest gap between two passes, so tracing never competes with the game for a whole core. */
	private val PASS_INTERVAL_NANOS = TimeUnit.MILLISECONDS.toNanos(10)

	/** Without a snapshot for this long, the world is gone or culling is off: forget every handle. */
	private const val IDLE_TIMEOUT_MILLIS = 1000L

	/** Boxes larger than this on any axis are always drawn; tracing them costs more than it saves. */
	private const val HITBOX_LIMIT = 32.0

	/** Matches the tracer's own box expansion, so range checks cover every voxel it visits. */
	private const val AABB_EXPANSION = 0.5

	private val pending = ArrayBlockingQueue<CullingSnapshot>(1)

	@Volatile private var culled: Set<Any> = emptySet()

	@Volatile private var nextPassNanos = 0L

	@Volatile private var worker: Thread? = null

	private var reportedFailure = false

	/** Render thread: true when a snapshot offered now would be traced. */
	fun wantsSnapshot(): Boolean = pending.isEmpty() && System.nanoTime() - nextPassNanos >= 0

	/** Render thread: hands over a complete snapshot. A snapshot offered while one is queued is dropped. */
	fun submit(snapshot: CullingSnapshot) {
		startWorker()
		pending.offer(snapshot)
	}

	/** Render thread: true while [handle] was hidden in the latest pass. */
	fun isCulled(handle: Any): Boolean = handle in culled

	/** Forget every result, for example when culling is switched off. */
	fun clear() {
		pending.clear()
		culled = emptySet()
	}

	private fun startWorker() {
		if (worker?.isAlive == true) return
		synchronized(this) {
			if (worker?.isAlive == true) return
			worker =
				Thread(::run, "Artemis Entity Culling").apply {
					isDaemon = true
					priority = Thread.NORM_PRIORITY - 1
					start()
				}
		}
	}

	private fun run() {
		val blocks = Blocks()
		var tracer: OcclusionCullingInstance? = null
		var tracerDistance = 0
		while (true) {
			val snapshot =
				try {
					pending.poll(IDLE_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
				} catch (_: InterruptedException) {
					culled = emptySet()
					return
				}
			if (snapshot == null) {
				culled = emptySet()
				continue
			}
			try {
				if (tracer == null || tracerDistance != snapshot.distance) {
					tracer = OcclusionCullingInstance(snapshot.distance, blocks)
					tracerDistance = snapshot.distance
				}
				blocks.world = snapshot.world
				culled = trace(tracer, snapshot)
			} catch (failure: Throwable) {
				culled = emptySet()
				if (!reportedFailure) {
					reportedFailure = true
					System.err.println("[Artemis] Entity culling pass failed, drawing everything: $failure")
				}
			} finally {
				blocks.world = null
				nextPassNanos = System.nanoTime() + PASS_INTERVAL_NANOS
			}
		}
	}

	private fun trace(tracer: OcclusionCullingInstance, snapshot: CullingSnapshot): Set<Any> {
		tracer.resetCache()
		val camera = Vec3d(snapshot.cameraX, snapshot.cameraY, snapshot.cameraZ)
		val cameraBlock = intArrayOf(blockFloor(camera.x), blockFloor(camera.y), blockFloor(camera.z))
		// The tracer's cache only covers this many blocks either side of the camera block.
		val reach = snapshot.distance - 2
		val min = Vec3d(0.0, 0.0, 0.0)
		val max = Vec3d(0.0, 0.0, 0.0)
		val hidden = Collections.newSetFromMap(IdentityHashMap<Any, Boolean>())
		for (index in 0 until snapshot.size) {
			min.set(snapshot.bound(index, 0), snapshot.bound(index, 1), snapshot.bound(index, 2))
			max.set(snapshot.bound(index, 3), snapshot.bound(index, 4), snapshot.bound(index, 5))
			if (!traceable(min, max, cameraBlock, reach)) continue
			if (!tracer.isAABBVisible(min, max, camera)) hidden.add(snapshot.handle(index))
		}
		return hidden
	}

	/** Finite, small enough, and wholly inside the tracer's range. Anything else stays visible. */
	private fun traceable(min: Vec3d, max: Vec3d, cameraBlock: IntArray, reach: Int): Boolean {
		val low = doubleArrayOf(min.x, min.y, min.z)
		val high = doubleArrayOf(max.x, max.y, max.z)
		for (axis in 0..2) {
			if (!low[axis].isFinite() || !high[axis].isFinite()) return false
			if (high[axis] - low[axis] > HITBOX_LIMIT) return false
			val first = blockFloor(low[axis] - AABB_EXPANSION) - cameraBlock[axis]
			val last = blockFloor(high[axis] + AABB_EXPANSION) - cameraBlock[axis]
			if (first < -reach || last > reach) return false
		}
		return true
	}

	/** Adapts the snapshot's [CullingWorld] to the tracer. Treats any failed read as transparent. */
	private class Blocks : DataProvider {
		var world: CullingWorld? = null

		// A failed chunk read reports the chunk as ready, so its blocks read as transparent.
		override fun prepareChunk(chunkX: Int, chunkZ: Int): Boolean =
			try {
				world?.prepareChunk(chunkX, chunkZ) ?: true
			} catch (_: RuntimeException) {
				true
			}

		override fun isOpaqueFullCube(x: Int, y: Int, z: Int): Boolean =
			try {
				world?.isOpaqueFullCube(x, y, z) ?: false
			} catch (_: RuntimeException) {
				false
			}
	}
}
