package com.github.conditioner.artemis.mod.impl.optimizations.terrain.render

import java.nio.ByteBuffer
import java.util.IdentityHashMap

class RegionStore(
	private val buffers: PageBuffers,
	val layers: Int,
	val alignment: Int = 1,
	pageBytes: Int = DEFAULT_PAGE_BYTES,
) {
	val pageBytes: Int = pageBytes / alignment * alignment

	private val regions = HashMap<Long, Region>()
	private val sections = IdentityHashMap<Any, Array<Allocation?>>()

	init {
		require(layers > 0) { "A region store needs at least one layer" }
		require(alignment > 0 && this.pageBytes > 0) { "Pages must hold at least one aligned unit" }
	}

	fun place(
		section: Any,
		sectionX: Int,
		sectionY: Int,
		sectionZ: Int,
		layer: Int,
		token: Any,
		data: ByteBuffer,
	): Allocation? {
		require(layer in 0 until layers) { "Layer $layer is outside 0 until $layers" }
		val bytes = data.remaining()
		val key = regionKey(sectionX, sectionY, sectionZ)
		val slots = sections[section]
		val old = slots?.get(layer)
		if (bytes == 0) {
			if (old != null) release(section, slots, layer)
			return null
		}
		val reserved = align(bytes)
		check(reserved > 0) { "A mesh of $bytes bytes does not fit an aligned page" }
		if (old != null && old.page.region.key == key && old.reserved == reserved) {
			buffers.write(old.page.handle, old.offset, data)
			old.bytes = bytes
			old.token = token
			return old
		}
		val vacated = if (old != null) release(section, slots, layer, keepEmptyPage = true) else null

		val region = regions.getOrPut(key) {
			Region(key, regionOriginX(sectionX), regionOriginY(sectionY), regionOriginZ(sectionZ))
		}
		var page: Page? = null
		var offset = -1
		for (candidate in region.pages) {
			offset = candidate.allocate(reserved)
			if (offset >= 0) {
				page = candidate
				break
			}
		}
		if (page == null) {
			val capacity = maxOf(pageBytes, reserved)
			page = Page(region, buffers.create(capacity), capacity)
			region.pages.add(page)
			offset = page.allocate(reserved)
		}
		val allocation = Allocation(page, offset, reserved, bytes, token)
		page.allocations++
		buffers.write(page.handle, offset, data)
		sections.getOrPut(section) { arrayOfNulls(layers) }[layer] = allocation
		if (vacated != null && vacated.allocations == 0) dropPage(vacated)
		return allocation
	}

	fun current(section: Any, layer: Int, token: Any?): Allocation? =
		sections[section]?.get(layer)?.takeIf { token != null && it.token === token }

	fun allocation(section: Any, layer: Int): Allocation? = sections[section]?.get(layer)

	fun remove(section: Any) {
		val slots = sections[section] ?: return
		for (layer in slots.indices) {
			if (slots[layer] != null) release(section, slots, layer)
		}
	}

	fun clear() {
		for (region in regions.values) {
			for (page in region.pages) buffers.delete(page.handle)
		}
		regions.clear()
		sections.clear()
	}

	val stats: RegionStoreStats
		get() {
			var pages = 0
			var capacity = 0L
			var allocations = 0
			for (region in regions.values) {
				pages += region.pages.size
				for (page in region.pages) {
					capacity += page.capacity
					allocations += page.allocations
				}
			}
			var used = 0L
			for (slots in sections.values) {
				for (allocation in slots) used += allocation?.bytes ?: 0
			}
			return RegionStoreStats(regions.size, pages, allocations, capacity, used)
		}

	private fun release(section: Any, slots: Array<Allocation?>, layer: Int, keepEmptyPage: Boolean = false): Page? {
		val allocation = slots[layer] ?: return null
		slots[layer] = null
		if (slots.all { it == null }) sections.remove(section)
		val page = allocation.page
		page.free(allocation.offset, allocation.reserved)
		if (--page.allocations == 0 && !keepEmptyPage) dropPage(page)
		return page
	}

	private fun dropPage(page: Page) {
		buffers.delete(page.handle)
		val region = page.region
		region.pages.remove(page)
		if (region.pages.isEmpty()) regions.remove(region.key)
	}

	private fun align(bytes: Int): Int = (bytes + alignment - 1) / alignment * alignment

	class Allocation internal constructor(
		internal val page: Page,
		val offset: Int,
		val reserved: Int,
		bytes: Int,
		token: Any,
	) {
		val buffer: Int
			get() = page.handle

		val regionX: Int
			get() = page.region.originX

		val regionY: Int
			get() = page.region.originY

		val regionZ: Int
			get() = page.region.originZ

		var bytes: Int = bytes
			internal set

		var token: Any = token
			internal set
	}

	internal class Region(val key: Long, val originX: Int, val originY: Int, val originZ: Int) {
		val pages = ArrayList<Page>(1)
	}

	internal class Page(val region: Region, val handle: Int, val capacity: Int) {
		private val offsets = ArrayList<Int>().apply { add(0) }
		private val sizes = ArrayList<Int>().apply { add(capacity) }
		var allocations = 0

		fun allocate(size: Int): Int {
			for (i in offsets.indices) {
				val free = sizes[i]
				if (free < size) continue
				val offset = offsets[i]
				if (free == size) {
					offsets.removeAt(i)
					sizes.removeAt(i)
				} else {
					offsets[i] = offset + size
					sizes[i] = free - size
				}
				return offset
			}
			return -1
		}

		fun free(offset: Int, size: Int) {
			var i = 0
			while (i < offsets.size && offsets[i] < offset) i++
			val joinsPrevious = i > 0 && offsets[i - 1] + sizes[i - 1] == offset
			val joinsNext = i < offsets.size && offset + size == offsets[i]
			when {
				joinsPrevious && joinsNext -> {
					sizes[i - 1] += size + sizes[i]
					offsets.removeAt(i)
					sizes.removeAt(i)
				}
				joinsPrevious -> sizes[i - 1] += size
				joinsNext -> {
					offsets[i] = offset
					sizes[i] += size
				}
				else -> {
					offsets.add(i, offset)
					sizes.add(i, size)
				}
			}
		}
	}

	companion object {
		const val DEFAULT_PAGE_BYTES = 1 shl 20
		const val REGION_WIDTH = 8
		const val REGION_HEIGHT = 4

		const val REGION_BLOCKS_WIDTH = REGION_WIDTH * 16
		const val REGION_BLOCKS_HEIGHT = REGION_HEIGHT * 16

		fun regionOriginX(sectionX: Int): Int = (sectionX shr 3) * REGION_BLOCKS_WIDTH

		fun regionOriginY(sectionY: Int): Int = (sectionY shr 2) * REGION_BLOCKS_HEIGHT

		fun regionOriginZ(sectionZ: Int): Int = (sectionZ shr 3) * REGION_BLOCKS_WIDTH

		fun sectionOffsetX(sectionX: Int): Int = (sectionX and REGION_WIDTH - 1) * 16

		fun sectionOffsetY(sectionY: Int): Int = (sectionY and REGION_HEIGHT - 1) * 16

		fun sectionOffsetZ(sectionZ: Int): Int = (sectionZ and REGION_WIDTH - 1) * 16

		fun regionKey(sectionX: Int, sectionY: Int, sectionZ: Int): Long {
			val x = (sectionX shr 3).toLong() and 0x1FFFFF
			val y = (sectionY shr 2).toLong() and 0x1FFFFF
			val z = (sectionZ shr 3).toLong() and 0x1FFFFF
			return (x shl 42) or (y shl 21) or z
		}
	}
}

data class RegionStoreStats(
	val regions: Int,
	val pages: Int,
	val allocations: Int,
	val pageBytes: Long,
	val usedBytes: Long,
)
