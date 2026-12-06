package com.github.conditioner.artemis.mod.impl.mousestrokes

import org.junit.Assert.*
import org.junit.Test

class MouseStrokesStateTest {
	private val source = Any()
	private fun MouseStrokesState.step(ms: Long, yaw: Double = 0.0, pitch: Double = 0.0, raw: Boolean = false, identity: Any = source) =
		update(ms * 1_000_000, identity, yaw, pitch, raw, 1.0, 60.0, 750.0)

	@Test fun firstSampleIsBaselineAndYawWrapTakesShortPath() {
		val state = MouseStrokesState()
		state.step(0, 179.0, 60.0)
		assertEquals(0.0, state.x, 0.0)
		state.step(20, -179.0, 63.0)
		assertEquals(2.0 / 60, state.x, 1e-9)
		assertEquals(3.0 / 60, state.y, 1e-9)
	}

	@Test fun motionClampsAndSettlesBackToCentre() {
		val state = MouseStrokesState()
		state.step(0)
		state.step(20, 170.0, -100.0)
		assertEquals(1.0, state.x, 0.0)
		assertEquals(-1.0, state.y, 0.0)
		for (ms in 40L..2200L step 20) state.step(ms, 170.0, -100.0)
		assertEquals(0.0, state.x, 0.0)
		assertEquals(0.0, state.y, 0.0)
		assertTrue(state.points.isEmpty())
	}

	@Test fun decayIsIndependentOfFrameRate() {
		fun simulate(step: Long): Double {
			val state = MouseStrokesState()
			state.step(0)
			state.step(20, 30.0)
			for (ms in (20 + step)..220 step step) state.step(ms, 30.0)
			return state.x
		}
		assertEquals(simulate(10), simulate(20), 1e-9)
	}

	@Test fun rawMotionDoesNotWrapAndModeChangesResetBaseline() {
		val state = MouseStrokesState()
		state.step(0, raw = true)
		state.step(20, 360.0, raw = true)
		assertEquals(1.0, state.x, 0.0)
		state.step(40, -90.0, raw = false)
		assertEquals(0.0, state.x, 0.0)
		assertTrue(state.points.isEmpty())
	}

	@Test fun playerChangeLongGapAndInvalidInputDiscardOldTrail() {
		val state = MouseStrokesState()
		state.step(0)
		state.step(20, 30.0)
		assertFalse(state.points.isEmpty())
		state.step(40, 90.0, identity = Any())
		assertTrue(state.points.isEmpty())
		state.step(60)
		state.step(80, 30.0)
		state.step(1000, 90.0)
		assertEquals(0.0, state.x, 0.0)
		state.step(1020, Double.NaN)
		assertTrue(state.points.isEmpty())
	}

	@Test fun historyIsTimeLimitedAndBoundedAtHighFrameRates() {
		val state = MouseStrokesState()
		state.step(0)
		for (ms in 1L..10_000L) state.step(ms, ms.toDouble(), raw = true)
		assertTrue(state.points.size in 2..46)
		assertTrue(state.points.all { 10_000_000_000L - it.time < 750_000_000L })
		state.reset()
		assertTrue(state.points.isEmpty())
		assertEquals(0.0, state.x, 0.0)
	}
}
