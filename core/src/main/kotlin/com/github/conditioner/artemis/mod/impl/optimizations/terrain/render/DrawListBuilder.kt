package com.github.conditioner.artemis.mod.impl.optimizations.terrain.render

class DrawListBuilder(private val store: RegionStore, private val stride: Int = store.alignment) {
	private val building = DrawRuns()
	private var layer = -1
	private var cameraX = 0.0
	private var cameraY = 0.0
	private var cameraZ = 0.0

	init {
		require(stride > 0) { "A vertex stride must be positive" }
	}

	fun begin(layer: Int, cameraX: Double, cameraY: Double, cameraZ: Double) {
		require(layer in 0 until store.layers) { "Layer $layer is outside 0 until ${store.layers}" }
		this.layer = layer
		this.cameraX = cameraX
		this.cameraY = cameraY
		this.cameraZ = cameraZ
		building.clear()
	}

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

	fun finish(out: DrawRuns) {
		check(layer >= 0) { "finish before begin" }
		out.copyFrom(building)
		building.clear()
		layer = -1
	}
}
