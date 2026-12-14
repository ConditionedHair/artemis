package com.github.conditioner.artemis.mod.impl.latency

/** One status exchange. Tick and close on the game thread; completion may arrive asynchronously. */
interface PingRequest : AutoCloseable {
	val complete: Boolean
	val result: Long?

	fun tick()
}
