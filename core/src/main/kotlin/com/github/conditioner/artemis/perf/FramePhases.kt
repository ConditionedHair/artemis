package com.github.conditioner.artemis.perf

internal object FramePhases {
	private const val CAPACITY = 120

	private enum class Stage { IDLE, OVERLAY, AWAIT_END }

	private var stage = Stage.IDLE
	private var previousEnd = -1L
	private var overlayStart = 0L
	private var overlayEnd = 0L

	private val renders = LongArray(CAPACITY)
	private val overlays = LongArray(CAPACITY)
	private val clients = LongArray(CAPACITY)
	private var next = 0
	private var size = 0
	private var renderSum = 0L
	private var overlaySum = 0L
	private var clientSum = 0L

	var latest = FramePhaseData()
		private set

	var discarded = 0L
		private set

	fun overlayStart(now: Long) {
		if (stage != Stage.IDLE) discarded++
		overlayStart = now
		stage = Stage.OVERLAY
	}

	fun overlayEnd(now: Long) {
		if (stage != Stage.OVERLAY || now < overlayStart) {
			discarded++
			stage = Stage.IDLE
			return
		}
		overlayEnd = now
		stage = Stage.AWAIT_END
	}

	fun frameEnd(now: Long) {
		if (stage != Stage.AWAIT_END || now < overlayEnd) {
			discarded++
			stage = Stage.IDLE
			return
		}
		stage = Stage.IDLE
		val start = previousEnd
		previousEnd = now
		if (start < 0L || now <= start) return
		if (overlayStart < start) {
			discarded++
			return
		}
		record(overlayStart - start, overlayEnd - overlayStart, now - overlayEnd)
	}

	fun reset() {
		stage = Stage.IDLE
		previousEnd = -1L
		overlayStart = 0L
		overlayEnd = 0L
		next = 0
		size = 0
		renderSum = 0L
		overlaySum = 0L
		clientSum = 0L
		latest = FramePhaseData()
		discarded = 0L
	}

	private fun record(renderNanos: Long, overlayNanos: Long, clientNanos: Long) {
		if (size == CAPACITY) {
			renderSum -= renders[next]
			overlaySum -= overlays[next]
			clientSum -= clients[next]
		} else {
			size++
		}
		renders[next] = renderNanos
		overlays[next] = overlayNanos
		clients[next] = clientNanos
		renderSum += renderNanos
		overlaySum += overlayNanos
		clientSum += clientNanos
		next = (next + 1) % CAPACITY
		latest = FramePhaseData(renderSum / size, overlaySum / size, clientSum / size, size)
	}
}

internal data class FramePhaseData(
	val renderNanos: Long = 0L,
	val overlayNanos: Long = 0L,
	val clientNanos: Long = 0L,
	val samples: Int = 0,
) {
	val totalNanos: Long
		get() = renderNanos + overlayNanos + clientNanos

	val afterWorldShare: Double
		get() = if (totalNanos <= 0L) 0.0 else (overlayNanos + clientNanos).toDouble() / totalNanos
}
