package com.github.conditioner.artemis.mod.impl.optimizations.culling

class CullingSnapshot(
	val world: CullingWorld,
	val cameraX: Double,
	val cameraY: Double,
	val cameraZ: Double,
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

	fun addBlock(handle: Any, x: Int, y: Int, z: Int) =
		add(handle, x - 1.0, y - 1.0, z - 1.0, x + 2.0, y + 2.0, z + 2.0)

	internal fun handle(index: Int): Any = handles[index]!!

	internal fun bound(index: Int, component: Int): Double = bounds[index * 6 + component]
}
