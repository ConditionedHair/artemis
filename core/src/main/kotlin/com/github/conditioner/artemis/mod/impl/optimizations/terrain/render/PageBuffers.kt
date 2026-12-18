package com.github.conditioner.artemis.mod.impl.optimizations.terrain.render

import java.nio.ByteBuffer

interface PageBuffers {
	fun create(bytes: Int): Int

	fun write(page: Int, offset: Int, data: ByteBuffer)

	fun delete(page: Int)
}
