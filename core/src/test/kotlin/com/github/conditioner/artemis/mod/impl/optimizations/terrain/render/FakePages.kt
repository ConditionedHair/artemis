package com.github.conditioner.artemis.mod.impl.optimizations.terrain.render

import java.nio.ByteBuffer

/** Pages as byte arrays, with every create and delete recorded. */
internal class FakePages : PageBuffers {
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

internal class Section(val name: String) {
	override fun toString() = name
}
