package com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion

internal interface OcclusionCache {
	fun resetCache()

	fun setVisible(x: Int, y: Int, z: Int)

	fun setHidden(x: Int, y: Int, z: Int)

	fun getState(x: Int, y: Int, z: Int): Int

	fun setLastHidden()

	fun setLastVisible()
}

internal class ArrayOcclusionCache(reach: Int) : OcclusionCache {
	private val reachX2 = reach * 2
	private val cache = ByteArray(reachX2 * reachX2 * reachX2 / 4)
	private val dirty = IntArray(MAX_DIRTY)
	private var dirtyCount = 0
	private var dirtyOverflow = false
	private var entry = 0
	private var offset = 0

	override fun resetCache() {
		if (dirtyOverflow) {
			cache.fill(0)
		} else {
			for (index in 0 until dirtyCount) cache[dirty[index]] = 0
		}
		dirtyCount = 0
		dirtyOverflow = false
	}

	override fun setVisible(x: Int, y: Int, z: Int) {
		select(x, y, z)
		mark(1 shl offset)
	}

	override fun setHidden(x: Int, y: Int, z: Int) {
		select(x, y, z)
		mark(1 shl (offset + 1))
	}

	override fun getState(x: Int, y: Int, z: Int): Int {
		select(x, y, z)
		return (cache[entry].toInt() shr offset) and 3
	}

	override fun setLastVisible() = mark(1 shl offset)

	override fun setLastHidden() = mark(1 shl (offset + 1))

	private fun select(x: Int, y: Int, z: Int) {
		val positionKey = x + y * reachX2 + z * reachX2 * reachX2
		entry = positionKey / 4
		offset = (positionKey % 4) * 2
	}

	private fun mark(bit: Int) {
		rememberDirty()
		cache[entry] = (cache[entry].toInt() or bit).toByte()
	}

	private fun rememberDirty() {
		if (cache[entry].toInt() != 0 || dirtyOverflow) return
		if (dirtyCount == MAX_DIRTY) {
			dirtyOverflow = true
			return
		}
		dirty[dirtyCount++] = entry
	}

	private companion object {
		const val MAX_DIRTY = 8192
	}
}
