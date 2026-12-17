package com.github.conditioner.artemis.mod.impl.optimizations.terrain.render

import java.nio.ByteBuffer

/**
 * Where [RegionStore] keeps its pages. A page is one fixed-size buffer that never grows or moves.
 * The 1.8.9 adapter makes each page a vertex buffer object; tests keep pages in memory.
 */
interface PageBuffers {
	/** Creates a page of [bytes] undefined bytes and returns its handle. */
	fun create(bytes: Int): Int

	/** Copies [data] from its position to its limit into [page] at [offset], leaving [data] unchanged. */
	fun write(page: Int, offset: Int, data: ByteBuffer)

	/** Releases [page]; its handle is not used again by the store. */
	fun delete(page: Int)
}
