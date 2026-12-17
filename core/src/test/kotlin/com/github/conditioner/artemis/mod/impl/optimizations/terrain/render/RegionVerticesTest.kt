package com.github.conditioner.artemis.mod.impl.optimizations.terrain.render

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RegionVerticesTest {
	private val stride = 28

	/** Vanilla BLOCK vertices: position, colour, UV, lightmap, in [order]. */
	private fun mesh(order: ByteOrder, vararg positions: Triple<Float, Float, Float>): ByteBuffer {
		val buffer = ByteBuffer.allocate(positions.size * stride).order(order)
		positions.forEachIndexed { i, (x, y, z) ->
			buffer.putFloat(x).putFloat(y).putFloat(z)
			buffer.put(byteArrayOf(i.toByte(), 0x7F, -1, 0x10))
			buffer.putFloat(0.25f + i).putFloat(0.75f)
			buffer.putShort(240).putShort((16 * i).toShort())
		}
		buffer.flip()
		return buffer
	}

	@Test
	fun `positions move by the offset and every other byte is copied unchanged`() {
		for (order in listOf(ByteOrder.LITTLE_ENDIAN, ByteOrder.BIG_ENDIAN)) {
			val source = mesh(order, Triple(0f, 0f, 0f), Triple(16f, 15.5f, -0.25f), Triple(0.0625f, 8f, 1f))
			val sourceBytes = ByteArray(source.remaining()).also { source.duplicate().get(it) }
			val target = ByteBuffer.allocate(256).order(order)
			RegionVertices.copyRegionRelative(source, target, stride, 112f, 48f, 16f)

			assertEquals(0, source.position())
			assertEquals(sourceBytes.size, target.limit())
			val expected = mesh(order, Triple(112f, 48f, 16f), Triple(128f, 63.5f, 15.75f), Triple(112.0625f, 56f, 17f))
			val actual = ByteArray(target.remaining()).also { target.duplicate().get(it) }
			assertContentEquals(ByteArray(expected.remaining()).also { expected.get(it) }, actual)
		}
	}

	@Test
	fun `a source slice is read from its position`() {
		val order = ByteOrder.nativeOrder()
		val whole = mesh(order, Triple(1f, 2f, 3f), Triple(4f, 5f, 6f))
		whole.position(stride)
		val target = ByteBuffer.allocateDirect(stride).order(order)
		RegionVertices.copyRegionRelative(whole, target, stride, 16f, 0f, 32f)
		assertEquals(listOf(20f, 5f, 38f), listOf(target.getFloat(0), target.getFloat(4), target.getFloat(8)))
	}

	@Test
	fun `bad input is rejected`() {
		val source = mesh(ByteOrder.LITTLE_ENDIAN, Triple(0f, 0f, 0f))
		assertFailsWith<IllegalArgumentException> {
			RegionVertices.copyRegionRelative(source, ByteBuffer.allocate(64).order(ByteOrder.BIG_ENDIAN), stride, 0f, 0f, 0f)
		}
		assertFailsWith<IllegalArgumentException> {
			RegionVertices.copyRegionRelative(source, ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN), stride, 0f, 0f, 0f)
		}
		assertFailsWith<IllegalArgumentException> {
			RegionVertices.copyRegionRelative(source, ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN), 24, 0f, 0f, 0f)
		}
	}

	@Test
	fun `section offsets and region origins follow the fixed grid`() {
		assertEquals(listOf(0, 16, 112, 0, 112), listOf(0, 1, 7, 8, -1).map(RegionStore::sectionOffsetX))
		assertEquals(listOf(0, 48, 0, 48), listOf(0, 3, 4, -1).map(RegionStore::sectionOffsetY))
		assertEquals(listOf(0, 0, 128, -128, -256), listOf(0, 7, 8, -1, -9).map(RegionStore::regionOriginZ))
		assertEquals(listOf(0, 64, -64), listOf(3, 4, -1).map(RegionStore::regionOriginY))
		for (section in -20..20) {
			assertEquals(section * 16, RegionStore.regionOriginX(section) + RegionStore.sectionOffsetX(section))
			assertEquals(section * 16, RegionStore.regionOriginY(section) + RegionStore.sectionOffsetY(section))
		}
	}
}
