package com.github.conditioner.artemis.perf

/**
 * Per-frame phase timings from the three marks in the vanilla render loop.
 *
 * Marks arrive in a fixed order once per frame: the head of `GuiIngame.renderGameOverlay`,
 * every return from it, then the return of `EntityRenderer.updateCameraAndRender`. The previous
 * frame end bounds the current frame, so [FramePhaseData.renderNanos] also contains the buffer
 * swap and any vsync wait that follows the camera update.
 *
 * Recording is unconditional. Three `System.nanoTime` calls and a few comparisons per frame are
 * cheaper than a settings lookup, and an always-on sampler cannot change the measured frame.
 */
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

	/** Marks that arrived out of order, without their prerequisite, or across a skipped frame. */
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
		// The first completed frame has no preceding end mark, so it cannot be split.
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

/** Rolling means over the last [FramePhaseData.samples] split frames. */
internal data class FramePhaseData(
	val renderNanos: Long = 0L,
	val overlayNanos: Long = 0L,
	val clientNanos: Long = 0L,
	val samples: Int = 0,
) {
	val totalNanos: Long
		get() = renderNanos + overlayNanos + clientNanos

	/** Share of the sampled frame spent after the world render, including this client's GUI. */
	val afterWorldShare: Double
		get() = if (totalNanos <= 0L) 0.0 else (overlayNanos + clientNanos).toDouble() / totalNanos
}
