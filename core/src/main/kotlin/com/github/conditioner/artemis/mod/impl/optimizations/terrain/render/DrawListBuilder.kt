package com.github.conditioner.artemis.mod.impl.optimizations.terrain.render

/**
 * Turns one layer's sections, in vanilla's draw order, into [DrawRuns] over [store]'s pages.
 *
 * Call [begin], then [add] for each section in the order vanilla would draw it (backwards for
 * TRANSLUCENT), then [finish]. Consecutive sections on the same page join one run; a page change
 * starts a new run, even back to a page an earlier run used, so the draws come out in exactly the
 * order of the [add] calls. That keeps translucent sections back to front across sections, regions
 * and pages. A section whose allocation was not built for its current token is skipped.
 *
 * A run's origin is its region's corner minus the camera, computed in double and stored as float,
 * as vanilla's `ChunkRenderContainer.preRenderChunk` does for a section. Meshes must already hold
 * region-relative positions ([RegionVertices]). Reuses its arrays: allocation-free once warm.
 */
class DrawListBuilder(private val store: RegionStore, private val stride: Int = store.alignment) {
	private val building = DrawRuns()
	private var layer = -1
	private var cameraX = 0.0
	private var cameraY = 0.0
	private var cameraZ = 0.0

	init {
		require(stride > 0) { "A vertex stride must be positive" }
	}

	/** Starts [layer]'s list for a camera at ([cameraX], [cameraY], [cameraZ]) in world blocks. */
	fun begin(layer: Int, cameraX: Double, cameraY: Double, cameraZ: Double) {
		require(layer in 0 until store.layers) { "Layer $layer is outside 0 until ${store.layers}" }
		this.layer = layer
		this.cameraX = cameraX
		this.cameraY = cameraY
		this.cameraZ = cameraZ
		building.clear()
	}

	/** Appends [section]'s mesh when it was built for [token]; returns whether it will draw. */
	fun add(section: Any, token: Any?): Boolean {
		check(layer >= 0) { "add before begin" }
		val allocation = store.current(section, layer, token) ?: return false
		val count = allocation.bytes / stride
		if (count == 0) return false
		val page = allocation.buffer
		if (building.size == 0 || building.page(building.size - 1) != page) {
			building.startRun(
				page,
				(allocation.regionX - cameraX).toFloat(),
				(allocation.regionY - cameraY).toFloat(),
				(allocation.regionZ - cameraZ).toFloat(),
			)
		}
		building.addDraw(allocation.offset / stride, count)
		return true
	}

	/** Writes the list into [out], replacing what it held, and ends this layer. */
	fun finish(out: DrawRuns) {
		check(layer >= 0) { "finish before begin" }
		out.copyFrom(building)
		building.clear()
		layer = -1
	}
}
