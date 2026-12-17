package com.github.conditioner.artemis.mod.impl.optimizations.culling

/**
 * One frame's culling candidates, collected on the render thread and handed whole to the culling
 * thread. Handles are opaque game objects compared by identity. Anything a version must always
 * draw is simply left out.
 */
class CullingSnapshot(
	val world: CullingWorld,
	val cameraX: Double,
	val cameraY: Double,
	val cameraZ: Double,
	/** Whole blocks traced from the camera; candidates beyond it are never culled. */
	val distance: Int,
	expectedSize: Int = 64,
) {
	private var handles = arrayOfNulls<Any>(expectedSize.coerceAtLeast(1))
	private var bounds = DoubleArray(handles.size * 6)

	var size = 0
		private set

	fun add(handle: Any, minX: Double, minY: Double, minZ: Double, maxX: Double, maxY: Double, maxZ: Double) {
		if (size == handles.size) {
			handles = handles.copyOf(size * 2)
			bounds = bounds.copyOf(size * 12)
		}
		handles[size] = handle
		val offset = size * 6
		bounds[offset] = minX
		bounds[offset + 1] = minY
		bounds[offset + 2] = minZ
		bounds[offset + 3] = maxX
		bounds[offset + 4] = maxY
		bounds[offset + 5] = maxZ
		size++
	}

	internal fun handle(index: Int): Any = handles[index]!!

	internal fun bound(index: Int, component: Int): Double = bounds[index * 6 + component]
}
