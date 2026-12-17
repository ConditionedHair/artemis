package com.github.conditioner.artemis.mod.impl.optimizations.terrain.render

import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DrawListBuilderTest {
	private val stride = 28

	private fun vertices(count: Int): ByteBuffer = ByteBuffer.wrap(ByteArray(count * stride))

	/** One run as (page, origin, (first, count) pairs), for whole-list comparisons. */
	private data class Run(val page: Int, val origin: Triple<Float, Float, Float>, val draws: List<Pair<Int, Int>>)

	private fun DrawRuns.toList(): List<Run> = (0 until size).map { run ->
		Run(
			page(run),
			Triple(originX(run), originY(run), originZ(run)),
			(start(run) until start(run) + length(run)).map { firsts[it] to counts[it] },
		)
	}

	private fun build(builder: DrawListBuilder, layer: Int, vararg sections: Pair<Section, Any?>, camera: Triple<Double, Double, Double> = Triple(0.0, 0.0, 0.0)): DrawRuns {
		builder.begin(layer, camera.first, camera.second, camera.third)
		for ((section, token) in sections) builder.add(section, token)
		return DrawRuns().also(builder::finish)
	}

	@Test
	fun `sections on one page form one run in add order, joining contiguous draws`() {
		val store = RegionStore(FakePages(), layers = 1, alignment = stride)
		val (a, b, c) = List(3) { Section("s$it") }
		store.place(a, 0, 0, 0, 0, "t", vertices(4)) // vertices 0..3
		store.place(b, 1, 0, 0, 0, "t", vertices(8)) // 4..11
		store.place(c, 2, 0, 0, 0, "t", vertices(4)) // 12..15
		val builder = DrawListBuilder(store)
		val page = store.current(a, 0, "t")!!.buffer

		val forwards = build(builder, 0, a to "t", b to "t", c to "t")
		assertEquals(listOf(Run(page, Triple(0f, 0f, 0f), listOf(0 to 16))), forwards.toList())

		val shuffled = build(builder, 0, c to "t", a to "t", b to "t")
		assertEquals(listOf(Run(page, Triple(0f, 0f, 0f), listOf(12 to 4, 0 to 12))), shuffled.toList())

		val backwards = build(builder, 0, c to "t", b to "t", a to "t")
		assertEquals(listOf(Run(page, Triple(0f, 0f, 0f), listOf(12 to 4, 4 to 8, 0 to 4))), backwards.toList())
		assertEquals(16, backwards.vertices())
	}

	@Test
	fun `translucent order is kept across region boundaries`() {
		val store = RegionStore(FakePages(), layers = 2, alignment = stride)
		val translucent = 1
		// Sections 7 and 8 on X sit in neighbouring regions; vanilla draws far to near.
		val near = Section("near")
		val middle = Section("middle")
		val far = Section("far")
		val farther = Section("farther")
		// Placed so no two neighbours in draw order are contiguous in their page.
		store.place(far, 8, 0, 0, translucent, "t", vertices(4))
		store.place(farther, 9, 0, 0, translucent, "t", vertices(4))
		store.place(near, 6, 0, 0, translucent, "t", vertices(4))
		store.place(middle, 7, 0, 0, translucent, "t", vertices(4))
		val east = store.current(far, translucent, "t")!!.buffer
		val west = store.current(near, translucent, "t")!!.buffer
		assertNotEquals(east, west)

		val camera = Triple(100.5, 70.25, 8.0)
		val runs = build(DrawListBuilder(store), translucent, farther to "t", far to "t", middle to "t", near to "t", camera = camera)
		assertEquals(
			listOf(
				Run(east, Triple((128 - 100.5).toFloat(), -70.25f, -8f), listOf(4 to 4, 0 to 4)),
				Run(west, Triple(-100.5f, -70.25f, -8f), listOf(4 to 4, 0 to 4)),
			),
			runs.toList(),
		)

		// Interleaving regions breaks runs at every change, back to pages earlier runs used.
		val interleaved = build(DrawListBuilder(store), translucent, far to "t", middle to "t", farther to "t", near to "t")
		assertEquals(listOf(east, west, east, west), interleaved.toList().map { it.page })
		assertEquals(listOf(listOf(0 to 4), listOf(4 to 4), listOf(4 to 4), listOf(0 to 4)), interleaved.toList().map { it.draws })
	}

	@Test
	fun `a page change inside one region starts a new run`() {
		// Two 4-vertex meshes per page.
		val store = RegionStore(FakePages(), layers = 1, alignment = stride, pageBytes = 8 * stride)
		val sections = List(4) { Section("s$it") }
		sections.forEachIndexed { i, section -> store.place(section, i, 0, 0, 0, "t", vertices(4)) }
		val pages = sections.map { store.current(it, 0, "t")!!.buffer }
		assertEquals(pages[0], pages[1])
		assertEquals(pages[2], pages[3])
		assertNotEquals(pages[0], pages[2])

		val runs = build(DrawListBuilder(store), 0, sections[3] to "t", sections[0] to "t", sections[1] to "t", sections[2] to "t")
		assertEquals(
			listOf(
				Run(pages[2], Triple(0f, 0f, 0f), listOf(4 to 4)),
				Run(pages[0], Triple(0f, 0f, 0f), listOf(0 to 8)),
				Run(pages[2], Triple(0f, 0f, 0f), listOf(0 to 4)),
			),
			runs.toList(),
		)
	}

	@Test
	fun `stale, missing and empty sections are skipped`() {
		val store = RegionStore(FakePages(), layers = 2, alignment = stride)
		val live = Section("live")
		val stale = Section("stale")
		val other = Section("otherLayer")
		val unknown = Section("unknown")
		store.place(live, 0, 0, 0, 0, "now", vertices(4))
		store.place(stale, 1, 0, 0, 0, "old", vertices(4))
		store.place(other, 2, 0, 0, 1, "now", vertices(4))
		val builder = DrawListBuilder(store)
		builder.begin(0, 0.0, 0.0, 0.0)
		assertFalse(builder.add(stale, "now"))
		assertFalse(builder.add(live, null))
		assertFalse(builder.add(other, "now"))
		assertFalse(builder.add(unknown, "now"))
		assertTrue(builder.add(live, "now"))
		val runs = DrawRuns()
		builder.finish(runs)
		assertEquals(listOf(listOf(0 to 4)), runs.toList().map { it.draws })

		builder.begin(0, 0.0, 0.0, 0.0)
		builder.finish(runs)
		assertEquals(0, runs.size)
		assertEquals(0, runs.draws)
	}

	@Test
	fun `origins are region corners minus the camera, rounded to float like vanilla`() {
		val store = RegionStore(FakePages(), layers = 1, alignment = stride)
		val section = Section("s")
		// Section (-1, 5, -9) is in region (-1, 1, -2): blocks (-128, 64, -256).
		store.place(section, -1, 5, -9, 0, "t", vertices(4))
		val camera = Triple(-123456.789, 71.62, 98765.4321)
		val run = build(DrawListBuilder(store), 0, section to "t", camera = camera).toList().single()
		assertEquals(Triple((-128 - camera.first).toFloat(), (64 - camera.second).toFloat(), (-256 - camera.third).toFloat()), run.origin)
	}

	@Test
	fun `output arrays are reused and grow past their first size`() {
		val store = RegionStore(FakePages(), layers = 1, alignment = stride, pageBytes = 4 * stride)
		// One mesh per page, so every section is its own run and its own draw.
		val sections = List(600) { Section("s$it") }
		sections.forEachIndexed { i, section -> store.place(section, i % 8, 0, 0, 0, "t", vertices(4)) }
		val builder = DrawListBuilder(store)
		val runs = DrawRuns()
		builder.begin(0, 0.0, 0.0, 0.0)
		sections.forEach { builder.add(it, "t") }
		builder.finish(runs)
		assertEquals(600, runs.size)
		assertEquals(600, runs.draws)
		assertEquals(sections.map { store.current(it, 0, "t")!!.buffer }, (0 until runs.size).map(runs::page))

		val firsts = runs.firsts
		builder.begin(0, 0.0, 0.0, 0.0)
		sections.take(10).forEach { builder.add(it, "t") }
		builder.finish(runs)
		assertEquals(10, runs.size)
		assertSame(firsts, runs.firsts)
	}

	@Test
	fun `misuse is rejected`() {
		val builder = DrawListBuilder(RegionStore(FakePages(), layers = 1, alignment = stride))
		assertFailsWith<IllegalStateException> { builder.add(Section("s"), "t") }
		assertFailsWith<IllegalStateException> { builder.finish(DrawRuns()) }
		assertFailsWith<IllegalArgumentException> { builder.begin(1, 0.0, 0.0, 0.0) }
	}
}
