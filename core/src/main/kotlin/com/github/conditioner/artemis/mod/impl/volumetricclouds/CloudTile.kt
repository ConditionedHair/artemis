package com.github.conditioner.artemis.mod.impl.volumetricclouds

data class CloudTile(val x: Int, val z: Int) {
	val originX: Double
		get() = x * SIZE

	val originZ: Double
		get() = z * SIZE

	companion object {
		const val SIZE = 128.0
	}
}
