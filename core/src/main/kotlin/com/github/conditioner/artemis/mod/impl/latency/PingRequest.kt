package com.github.conditioner.artemis.mod.impl.latency

interface PingRequest : AutoCloseable {
	val complete: Boolean
	val result: Long?

	fun tick()
}
