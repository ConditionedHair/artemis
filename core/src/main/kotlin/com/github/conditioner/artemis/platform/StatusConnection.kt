package com.github.conditioner.artemis.platform

interface StatusConnection : AutoCloseable {
	fun request()

	fun tick(): Boolean

	override fun close()
}
