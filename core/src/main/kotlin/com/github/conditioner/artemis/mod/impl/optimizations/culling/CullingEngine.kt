package com.github.conditioner.artemis.mod.impl.optimizations.culling

import com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion.DataProvider
import com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion.OcclusionCullingInstance
import com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion.Vec3d
import com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion.blockFloor
import java.util.Collections
import java.util.IdentityHashMap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit

object CullingEngine {
	private val PASS_INTERVAL_NANOS = TimeUnit.MILLISECONDS.toNanos(10)

	private const val IDLE_TIMEOUT_MILLIS = 1000L

	private const val HITBOX_LIMIT = 32.0

	private const val AABB_EXPANSION = 0.5

	private val pending = ArrayBlockingQueue<CullingSnapshot>(1)

	@Volatile private var culled: Set<Any> = emptySet()

	@Volatile private var nextPassNanos = 0L

	@Volatile private var worker: Thread? = null

	private var reportedFailure = false

	fun wantsSnapshot(): Boolean = pending.isEmpty() && System.nanoTime() - nextPassNanos >= 0

	fun submit(snapshot: CullingSnapshot) {
		startWorker()
		pending.offer(snapshot)
	}

	fun isCulled(handle: Any): Boolean = handle in culled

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

	private class Blocks : DataProvider {
		var world: CullingWorld? = null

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
