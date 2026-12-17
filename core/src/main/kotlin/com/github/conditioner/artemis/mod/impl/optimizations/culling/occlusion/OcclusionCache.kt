// Ported from LogisticsCraft/OcclusionCulling at b3b6fdd73e05b179b8579b0a6205463c26f4285c (MIT).
// License: META-INF/licenses/OcclusionCulling-LICENSE.txt
package com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion

/** Per-block trace results relative to the camera block: 0 unchecked, 1 visible, 2 occluding. */
internal interface OcclusionCache {
	fun resetCache()

	fun setVisible(x: Int, y: Int, z: Int)

	fun setHidden(x: Int, y: Int, z: Int)

	fun getState(x: Int, y: Int, z: Int): Int

	/** Marks the block last passed to [getState]. */
	fun setLastHidden()

	/** Marks the block last passed to [getState]. */
	fun setLastVisible()
}

/** Two bits per block in a cube `2 * reach` wide: `(2 * reach)^3 / 4` bytes. */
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

	/** Remembers the current entry for the next reset if it is still zero. */
	private fun rememberDirty() {
		if (cache[entry].toInt() != 0 || dirtyOverflow) return
		if (dirtyCount == MAX_DIRTY) {
			dirtyOverflow = true
			return
		}
		dirty[dirtyCount++] = entry
	}

	private companion object {
		/** Past this many touched entries a reset clears the whole array instead. */
		const val MAX_DIRTY = 8192
	}
}
