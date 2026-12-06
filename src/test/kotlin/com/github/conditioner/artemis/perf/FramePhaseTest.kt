package com.github.conditioner.artemis.perf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FramePhaseTest {
	private var cursor = 0L

	@Before
	fun resetRecorder() {
		FramePhases.reset()
		cursor = 0L
	}

	/** Advances one whole frame whose three buckets have the requested durations. */
	private fun advance(render: Long, overlay: Long, client: Long) {
		FramePhases.overlayStart(cursor + render)
		FramePhases.overlayEnd(cursor + render + overlay)
		FramePhases.frameEnd(cursor + render + overlay + client)
		cursor += render + overlay + client
	}

	@Test
	fun completeFrameSplitsIntoRenderOverlayAndClient() {
		advance(1_000, 50, 50)
		advance(2_000, 100, 100)
		assertEquals(FramePhaseData(2_000, 100, 100, 1), FramePhases.latest)
		assertEquals(2_200, FramePhases.latest.totalNanos)
	}

	@Test
	fun firstCompletedFrameIsNotSampled() {
		advance(1_000, 50, 50)
		assertEquals(0, FramePhases.latest.samples)
		advance(1_000, 50, 50)
		assertEquals(1, FramePhases.latest.samples)
	}

	@Test
	fun meansSpanTheWholeWindowAndDropEvictedFrames() {
		advance(1_000, 100, 100)
		repeat(60) { advance(1_000, 100, 100) }
		repeat(60) { advance(3_000, 300, 300) }
		assertEquals(120, FramePhases.latest.samples)
		assertEquals(FramePhaseData(2_000, 200, 200, 120), FramePhases.latest)
		repeat(30) { advance(3_000, 300, 300) }
		// Thirty old frames remain in the ring, so the mean moves off the exact window value.
		assertEquals(120, FramePhases.latest.samples)
		assertEquals(FramePhaseData(2_500, 250, 250, 120), FramePhases.latest)
	}

	@Test
	fun reversedOverlayBoundariesAreDiscarded() {
		FramePhases.overlayStart(100)
		FramePhases.overlayEnd(99)
		assertEquals(1, FramePhases.discarded)
		advance(1_000, 50, 50)
		assertEquals(0, FramePhases.latest.samples)
	}

	@Test
	fun repeatedOverlayStartDropsThePartialFrame() {
		FramePhases.overlayStart(100)
		FramePhases.overlayStart(200)
		assertEquals(1, FramePhases.discarded)
		FramePhases.overlayEnd(250)
		FramePhases.frameEnd(300)
		assertEquals(0, FramePhases.latest.samples)
	}

	@Test
	fun frameEndWithoutOverlayEndIsDiscarded() {
		FramePhases.frameEnd(100)
		assertEquals(1, FramePhases.discarded)
		assertEquals(0, FramePhases.latest.samples)
	}

	@Test
	fun afterWorldShareCombinesOverlayAndClient() {
		advance(1_000, 500, 500)
		advance(1_000, 500, 500)
		assertEquals(0.5, FramePhases.latest.afterWorldShare, 1e-9)
	}

	@Test
	fun emptyDataReportsNoShareAndNoSamples() {
		val data = FramePhases.latest
		assertEquals(0, data.samples)
		assertFalse(data.afterWorldShare > 0.0)
	}

	@Test
	fun resetClearsSamplesAndDiscards() {
		advance(1_000, 500, 500)
		advance(1_000, 500, 500)
		FramePhases.overlayStart(10)
		FramePhases.reset()
		assertEquals(FramePhaseData(), FramePhases.latest)
		assertEquals(0, FramePhases.discarded)
		assertTrue(FramePhases.latest.afterWorldShare <= 0.0)
	}
}
