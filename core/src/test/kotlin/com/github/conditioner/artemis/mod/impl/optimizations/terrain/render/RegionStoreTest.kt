package com.github.conditioner.artemis.mod.impl.optimizations.terrain.render

import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RegionStoreTest {
	/** Pages as byte arrays, with every create and delete recorded. */
	private class FakePages : PageBuffers {
		val pages = HashMap<Int, ByteArray>()
		val created = ArrayList<Int>()
		val deleted = ArrayList<Int>()
		private var next = 1

		override fun create(bytes: Int): Int {
			val handle = next++
			pages[handle] = ByteArray(bytes)
			created += handle
			return handle
		}

		override fun write(page: Int, offset: Int, data: ByteBuffer) {
			val target = checkNotNull(pages[page]) { "Write to deleted page $page" }
			data.duplicate().get(target, offset, data.remaining())
		}

		override fun delete(page: Int) {
			checkNotNull(pages.remove(page)) { "Page $page deleted twice" }
			deleted += page
		}

		fun read(allocation: RegionStore.Allocation): ByteArray =
			pages.getValue(allocation.buffer).copyOfRange(allocation.offset, allocation.offset + allocation.bytes)
	}

	private class Section(val name: String) {
		override fun toString() = name
	}

	private fun mesh(bytes: Int, fill: Int = bytes): ByteBuffer =
		ByteBuffer.wrap(ByteArray(bytes) { (fill + it).toByte() })

	@Test
	fun `allocations are first-fit, aligned and hold their bytes`() {
		val pages = FakePages()
		val store = RegionStore(pages, layers = 4, alignment = 28, pageBytes = 1000)
		assertEquals(980, store.pageBytes)
		val a = assertNotNull(store.place(Section("a"), 0, 0, 0, 0, "ta", mesh(56)))
		val b = assertNotNull(store.place(Section("b"), 1, 0, 0, 0, "tb", mesh(30)))
		val c = assertNotNull(store.place(Section("c"), 2, 0, 0, 0, "tc", mesh(28, 7)))
		assertEquals(listOf(0, 56, 112), listOf(a.offset, b.offset, c.offset))
		assertEquals(56, b.reserved)
		assertEquals(30, b.bytes)
		assertTrue(listOf(a, b, c).all { it.offset % 28 == 0 })
		assertEquals(1, pages.created.size)
		assertContentEquals(mesh(28, 7).array(), pages.read(c))
		val stats = store.stats
		assertEquals(RegionStoreStats(1, 1, 3, 980, 114), stats)
	}

	@Test
	fun `freed space coalesces and is reused first-fit`() {
		val pages = FakePages()
		val store = RegionStore(pages, layers = 1, pageBytes = 300)
		val sections = List(3) { Section("s$it") }
		sections.forEach { store.place(it, 0, 0, 0, 0, "t", mesh(100)) }
		store.remove(sections[0])
		store.remove(sections[1])
		// 200 bytes only fit once the two freed neighbours have merged.
		val big = Section("big")
		val merged = assertNotNull(store.place(big, 0, 0, 0, 0, "t", mesh(200)))
		assertEquals(0, merged.offset)
		assertEquals(1, pages.created.size)

		store.remove(Section("absent"))
		store.remove(sections[2])
		val tail = assertNotNull(store.place(Section("tail"), 0, 0, 0, 0, "t", mesh(100)))
		assertEquals(200, tail.offset)
		store.remove(big)
		assertEquals(1, store.stats.allocations)
	}

	@Test
	fun `coalesces with the following free block`() {
		val pages = FakePages()
		val store = RegionStore(pages, layers = 1, pageBytes = 400)
		val sections = List(4) { Section("s$it") }
		sections.forEach { store.place(it, 0, 0, 0, 0, "t", mesh(100)) }
		store.remove(sections[2])
		store.remove(sections[1])
		val joined = assertNotNull(store.place(Section("joined"), 0, 0, 0, 0, "t", mesh(200)))
		assertEquals(100, joined.offset)
		assertEquals(1, pages.created.size)
	}

	@Test
	fun `a region adds pages when full and deletes empty ones`() {
		val pages = FakePages()
		val store = RegionStore(pages, layers = 1, pageBytes = 100)
		val first = Section("first")
		val second = Section("second")
		val a = assertNotNull(store.place(first, 0, 0, 0, 0, "t", mesh(80)))
		val b = assertNotNull(store.place(second, 0, 0, 0, 0, "t", mesh(80)))
		assertTrue(a.buffer != b.buffer)
		assertEquals(2, store.stats.pages)
		store.remove(first)
		assertEquals(listOf(a.buffer), pages.deleted)
		assertEquals(1, store.stats.regions)
		store.remove(second)
		assertEquals(RegionStoreStats(0, 0, 0, 0, 0), store.stats)
		assertTrue(pages.pages.isEmpty())
	}

	@Test
	fun `an oversized mesh gets its own larger page`() {
		val pages = FakePages()
		val store = RegionStore(pages, layers = 1, alignment = 28, pageBytes = 100)
		val big = assertNotNull(store.place(Section("big"), 0, 0, 0, 0, "t", mesh(300)))
		assertEquals(308, pages.pages.getValue(big.buffer).size)
		assertEquals(0, big.offset)
	}

	@Test
	fun `regions follow the eight by four by eight section grid`() {
		val pages = FakePages()
		val store = RegionStore(pages, layers = 1)
		val inside = listOf(Triple(0, 0, 0), Triple(7, 3, 7), Triple(3, 1, 5))
		inside.forEachIndexed { i, (x, y, z) -> store.place(Section("in$i"), x, y, z, 0, "t", mesh(4)) }
		assertEquals(1, store.stats.regions)
		store.place(Section("east"), 8, 0, 0, 0, "t", mesh(4))
		store.place(Section("up"), 0, 4, 0, 0, "t", mesh(4))
		store.place(Section("west"), -1, 0, 0, 0, "t", mesh(4))
		store.place(Section("north"), 0, 0, -8, 0, "t", mesh(4))
		store.place(Section("north2"), 0, 0, -9, 0, "t", mesh(4))
		assertEquals(6, store.stats.regions)
		assertEquals(RegionStore.regionKey(-8, 0, 0), RegionStore.regionKey(-1, 3, 7))
		assertTrue(RegionStore.regionKey(-1, 0, 0) != RegionStore.regionKey(0, 0, 0))
	}

	@Test
	fun `only the current token is drawn`() {
		val store = RegionStore(FakePages(), layers = 2)
		val section = Section("s")
		val built = Any()
		val placed = assertNotNull(store.place(section, 0, 0, 0, 1, built, mesh(8)))
		assertSame(placed, store.current(section, 1, built))
		assertNull(store.current(section, 1, Any()), "A different compiled chunk is stale")
		assertNull(store.current(section, 1, null))
		assertNull(store.current(section, 0, built), "Another layer has no mesh")
		assertNull(store.current(Section("other"), 1, built))
	}

	@Test
	fun `a late upload for an old compile never draws and is replaced by the next`() {
		val pages = FakePages()
		val store = RegionStore(pages, layers = 1, pageBytes = 64)
		val section = Section("s")
		val old = Any()
		val now = Any()
		store.place(section, 0, 0, 0, 0, old, mesh(16))
		// The section's compiled chunk is now `now`, but an upload built for `old` arrives late.
		assertNull(store.current(section, 0, now))
		val fresh = assertNotNull(store.place(section, 0, 0, 0, 0, now, mesh(16, 3)))
		assertSame(fresh, store.current(section, 0, now))
		assertNull(store.current(section, 0, old))
		assertEquals(1, store.stats.allocations)
		assertContentEquals(mesh(16, 3).array(), pages.read(fresh))
	}

	@Test
	fun `same-size reuploads in one region replace in place`() {
		val pages = FakePages()
		val store = RegionStore(pages, layers = 1, alignment = 28)
		val section = Section("s")
		val first = assertNotNull(store.place(section, 1, 1, 1, 0, "a", mesh(56, 1)))
		val resorted = assertNotNull(store.place(section, 2, 2, 2, 0, "b", mesh(56, 9)))
		assertSame(first, resorted)
		assertEquals("b", resorted.token)
		assertContentEquals(mesh(56, 9).array(), pages.read(resorted))
		val smaller = assertNotNull(store.place(section, 2, 2, 2, 0, "b", mesh(28)))
		assertEquals(28, smaller.reserved)
		assertEquals(0, smaller.offset, "Freed before allocating, so the same space is reused")
		assertEquals(smaller.buffer, first.buffer, "The briefly empty page is kept for the new mesh")
		assertEquals(1, store.stats.allocations)
		assertTrue(pages.deleted.isEmpty())
	}

	@Test
	fun `a repositioned section moves to its new region and frees the old one`() {
		val pages = FakePages()
		val store = RegionStore(pages, layers = 2)
		val section = Section("reused")
		val before = assertNotNull(store.place(section, 0, 0, 0, 0, "old", mesh(16)))
		store.place(section, 0, 0, 0, 1, "old", mesh(8))
		val moved = assertNotNull(store.place(section, 40, 2, -20, 0, "new", mesh(16)))
		assertTrue(moved.buffer != before.buffer)
		assertEquals(2, store.stats.regions, "The old position's other layer still holds its region")
		assertNull(store.current(section, 1, "new"))
		store.place(section, 40, 2, -20, 1, "new", mesh(0))
		assertEquals(1, store.stats.regions)
		assertEquals(listOf(before.buffer), pages.deleted)
		assertSame(moved, store.current(section, 0, "new"))
	}

	@Test
	fun `an empty mesh frees the layer`() {
		val pages = FakePages()
		val store = RegionStore(pages, layers = 1)
		val section = Section("s")
		store.place(section, 0, 0, 0, 0, "t", mesh(10))
		assertNull(store.place(section, 0, 0, 0, 0, "t", mesh(0)))
		assertNull(store.current(section, 0, "t"))
		assertEquals(0, store.stats.pages)
		assertNull(store.place(Section("never"), 0, 0, 0, 0, "t", mesh(0)))
		assertEquals(1, pages.created.size)
	}

	@Test
	fun `clear deletes every page and forgets sections`() {
		val pages = FakePages()
		val store = RegionStore(pages, layers = 1, pageBytes = 32)
		val sections = List(5) { Section("s$it") }
		sections.forEachIndexed { i, s -> store.place(s, i * 8, 0, 0, 0, "t", mesh(20)) }
		assertEquals(5, store.stats.pages)
		store.clear()
		assertTrue(pages.pages.isEmpty())
		assertEquals(5, pages.deleted.size)
		assertNull(store.current(sections[0], 0, "t"))
		store.remove(sections[0])
		assertEquals(5, pages.deleted.size, "Removing after clear deletes nothing twice")
	}

	@Test
	fun `random churn keeps allocations disjoint and pages exact`() {
		val pages = FakePages()
		val store = RegionStore(pages, layers = 4, alignment = 28, pageBytes = 4096)
		val random = java.util.Random(42)
		val sections = List(64) { Section("s$it") }
		repeat(5000) {
			val section = sections[random.nextInt(sections.size)]
			when (random.nextInt(10)) {
				0 -> store.remove(section)
				else -> {
					val size = if (random.nextInt(50) == 0) 5000 + random.nextInt(3000) else random.nextInt(60) * 28
					store.place(section, random.nextInt(24), random.nextInt(8), random.nextInt(24), random.nextInt(4), it, mesh(size))
				}
			}
			if (it % 100 == 0) {
				val live = sections.flatMap { s -> (0 until 4).mapNotNull { layer -> store.allocation(s, layer) } }
				for ((buffer, group) in live.groupBy { a -> a.buffer }) {
					val size = assertNotNull(pages.pages[buffer], "Allocation in a deleted page").size
					val sorted = group.sortedBy { a -> a.offset }
					sorted.zipWithNext().forEach { (x, y) -> assertTrue(x.offset + x.reserved <= y.offset) }
					assertTrue(sorted.last().let { a -> a.offset + a.reserved <= size })
				}
				assertEquals(live.size, store.stats.allocations)
				assertEquals(live.map { a -> a.buffer }.toSet(), pages.pages.keys, "No empty page survives")
			}
		}
	}

	@Test
	fun `rejects layers outside the store`() {
		val store = RegionStore(FakePages(), layers = 2)
		assertFailsWith<IllegalArgumentException> { store.place(Section("s"), 0, 0, 0, 2, "t", mesh(4)) }
	}
}
