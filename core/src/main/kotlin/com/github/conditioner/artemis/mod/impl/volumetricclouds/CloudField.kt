package com.github.conditioner.artemis.mod.impl.volumetricclouds

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

class CloudField<B : Any>(private val buffers: CloudBuffers<B>) {
	private class Loaded<B : Any>(val shape: CloudShape, val buffer: B?, val vertexCount: Int)

	private val loaded = HashMap<CloudTile, Loaded<B>>()
	private val building = HashSet<CloudTile>()
	private val finished = ConcurrentLinkedQueue<CloudMesh>()

	private var drift = 0.0
	private var previousTicks = Double.NaN

	fun advance(ticks: Double, speed: Double): Double {
		val elapsed = ticks - previousTicks
		if (previousTicks.isNaN()) {
			drift = ticks * BLOCKS_PER_TICK
		} else if (elapsed in -LONGEST_STEP..LONGEST_STEP) {
			drift += elapsed * BLOCKS_PER_TICK * speed
		}
		previousTicks = ticks
		return drift
	}

	internal fun draws(
		x: Double,
		y: Double,
		z: Double,
		distance: Double,
		shape: CloudShape,
		frustum: CloudFrustum,
	): List<CloudDraw<B>> {
		receive()
		val near = tilesWithin(x, z, distance)
		discardOutside(x, z, distance + CloudTile.SIZE)
		request(near, shape)
		return near.asReversed().mapNotNull { tile ->
			val entry = loaded[tile] ?: return@mapNotNull null
			val buffer = entry.buffer ?: return@mapNotNull null
			val offsetX = tile.originX - x
			val offsetZ = tile.originZ - z
			val margin = CloudShape.PUFF_HALF_WIDTH * CloudShape.LARGEST_SWELL + entry.shape.spacing
			val visible =
				frustum.shows(
					offsetX - margin,
					entry.shape.lowest - y,
					offsetZ - margin,
					offsetX + CloudTile.SIZE + margin,
					entry.shape.highest - y,
					offsetZ + CloudTile.SIZE + margin,
				)
			if (!visible) return@mapNotNull null
			CloudDraw(
				buffer,
				if (y > entry.shape.middle) 0 else entry.vertexCount,
				entry.vertexCount,
				floatArrayOf(
					offsetX.toFloat(),
					-y.toFloat(),
					offsetZ.toFloat(),
					0f,
					phase(tile.x),
					phase(tile.z),
					0f,
					0f,
				),
			)
		}
	}

	fun clear() {
		loaded.values.forEach { it.buffer?.let(buffers::release) }
		loaded.clear()
	}

	private fun receive() {
		while (true) {
			val mesh = finished.poll() ?: return
			building.remove(mesh.tile)
			val buffer = if (mesh.vertexCount > 0) buffers.upload(mesh) else null
			loaded.put(mesh.tile, Loaded(mesh.shape, buffer, mesh.vertexCount))?.buffer?.let(buffers::release)
		}
	}

	private fun request(near: List<CloudTile>, shape: CloudShape) {
		for (tile in near) {
			if (building.size >= MOST_BUILDING) return
			if (loaded[tile]?.shape == shape || !building.add(tile)) continue
			builder.execute { finished += CloudMesh.build(tile, shape) }
		}
	}

	private fun discardOutside(x: Double, z: Double, distance: Double) {
		val entries = loaded.entries.iterator()
		while (entries.hasNext()) {
			val (tile, entry) = entries.next()
			if (separation(tile, x, z) <= distance) continue
			entry.buffer?.let(buffers::release)
			entries.remove()
		}
	}

	private fun tilesWithin(x: Double, z: Double, distance: Double): List<CloudTile> {
		val columns = floor((x - distance) / CloudTile.SIZE).toInt()..ceil((x + distance) / CloudTile.SIZE).toInt()
		val rows = floor((z - distance) / CloudTile.SIZE).toInt()..ceil((z + distance) / CloudTile.SIZE).toInt()
		return columns
			.flatMap { column -> rows.map { CloudTile(column, it) } }
			.filter { separation(it, x, z) <= distance }
			.sortedBy { separation(it, x, z) }
	}

	private fun separation(tile: CloudTile, x: Double, z: Double): Double {
		val acrossX = x - x.coerceIn(tile.originX, tile.originX + CloudTile.SIZE)
		val acrossZ = z - z.coerceIn(tile.originZ, tile.originZ + CloudTile.SIZE)
		return hypot(acrossX, acrossZ)
	}

	private fun phase(tile: Int): Float = (Math.floorMod(tile, TILES_PER_PHASE) * CloudTile.SIZE).toFloat()

	private companion object {
		const val BLOCKS_PER_TICK = 0.03
		const val LONGEST_STEP = 100.0
		const val MOST_BUILDING = 6
		const val TILES_PER_PHASE = 8

		val builder: ExecutorService =
			Executors.newSingleThreadExecutor { task ->
				Thread(task, "Artemis Clouds").apply {
					isDaemon = true
					priority = Thread.MIN_PRIORITY
				}
			}
	}
}
