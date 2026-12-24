package com.github.conditioner.artemis.platform

class StatusPing(private val connect: (StatusPing) -> StatusConnection?) : PingRequest {
	private val stateLock = Any()

	@Volatile private var connection: StatusConnection? = null
	private var sentAt: Long? = null

	@Volatile
	override var complete = false
		private set

	@Volatile
	override var result: Long? = null
		private set

	init {
		try {
			Thread(::open, "Artemis-status-ping").apply { isDaemon = true }.start()
		} catch (_: Exception) {
			finish(null)
		}
	}

	fun answered(sendPing: (Long) -> Unit) {
		if (complete || sentAt != null) return
		try {
			val now = System.nanoTime()
			sentAt = now
			sendPing(now)
		} catch (_: Exception) {
			finish(null)
		}
	}

	fun ponged() = finish(sentAt?.let { (System.nanoTime() - it) / 1_000_000L })

	fun failed() = finish(null)

	override fun tick() {
		if (complete) return
		val active = connection ?: return
		try {
			if (!active.tick()) finish(null)
		} catch (_: Exception) {
			finish(null)
		}
	}

	override fun close() = finish(null)

	private fun open() {
		try {
			if (complete) return
			val opened = connect(this) ?: return finish(null)
			if (accept(opened)) opened.request() else closeQuietly(opened)
		} catch (_: Exception) {
			finish(null)
		}
	}

	private fun accept(opened: StatusConnection): Boolean =
		synchronized(stateLock) {
			if (!complete) connection = opened
			!complete
		}

	private fun finish(value: Long?) {
		val active = synchronized(stateLock) {
			if (complete) return
			result = value
			complete = true
			connection.also { connection = null }
		}
		active?.let(::closeQuietly)
	}

	private fun closeQuietly(active: StatusConnection) {
		try {
			active.close()
		} catch (_: Exception) {
		}
	}
}
