package com.github.conditioner.artemis.platform

interface PingRequest : AutoCloseable {
	val complete: Boolean
	val result: Long?

	fun tick()
}
