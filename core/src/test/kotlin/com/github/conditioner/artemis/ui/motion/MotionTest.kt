package com.github.conditioner.artemis.ui.motion

import java.awt.Color
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MotionTest {
	private var now = 0L

	@BeforeTest
	fun installClock() {
		now = 1_000_000_000L
		Motion.clock = { now }
		Motion.reduced = false
	}

	@AfterTest
	fun restore() {
		Motion.clock = System::nanoTime
		Motion.reduced = false
	}

	private fun advance(millis: Long) {
		now += millis * 1_000_000L
	}

	@Test
	fun easingsStartAndEndAtTheirEndpoints() {
		for (easing in listOf(Easings.linear, Easings.quick, Easings.standard, Easings.spring, Easings.exit)) {
			assertEquals(0.0, easing.ease(0.0), 1e-6)
			assertEquals(1.0, easing.ease(1.0), 1e-6)
		}
	}

	@Test
	fun springOvershootsBeforeSettling() {
		val peak = (1..99).maxOf { Easings.spring.ease(it / 100.0) }
		assertTrue(peak > 1.0, "spring should overshoot, peaked at $peak")
	}

	@Test
	fun standardIsMonotonic() {
		var previous = 0.0
		for (step in 1..100) {
			val value = Easings.standard.ease(step / 100.0)
			assertTrue(value >= previous - 1e-9)
			previous = value
		}
	}

	@Test
	fun animatedReachesTargetAfterItsDuration() {
		val animated = Animated(0.0, MotionToken.STANDARD)
		animated.animateTo(10.0)
		assertTrue(animated.isRunning)
		advance(MotionToken.STANDARD.millis / 2)
		assertTrue(animated.value in 0.0..10.0)
		advance(MotionToken.STANDARD.millis)
		assertEquals(10.0, animated.value, 1e-9)
		assertFalse(animated.isRunning)
	}

	@Test
	fun interruptingContinuesFromTheCurrentValue() {
		val animated = Animated(0.0, MotionToken.QUICK)
		animated.animateTo(10.0)
		advance(MotionToken.QUICK.millis / 2)
		val midway = animated.value
		animated.animateTo(0.0)
		assertEquals(midway, animated.value, 1e-9)
		advance(MotionToken.QUICK.millis)
		assertEquals(0.0, animated.value, 1e-9)
	}

	@Test
	fun delayHoldsTheStartValue() {
		val animated = Animated(0.0)
		animated.play(2.0, 5.0, MotionToken.ENTER, delayMillis = 100L)
		advance(50)
		assertEquals(2.0, animated.value, 1e-9)
		advance(50 + MotionToken.ENTER.millis)
		assertEquals(5.0, animated.value, 1e-9)
	}

	@Test
	fun reducedMotionSnapsUnlessEssential() {
		Motion.reduced = true
		val movement = Animated(0.0)
		movement.animateTo(1.0)
		assertEquals(1.0, movement.value)
		assertFalse(movement.isRunning)
		val fade = Animated(0.0, MotionToken.QUICK, essential = true)
		fade.animateTo(1.0)
		assertTrue(fade.value < 1.0)
		assertEquals(1.0, Motion.segment(0.0, 0.0, 100.0, Easings.linear))
	}

	@Test
	fun staggerIsCapped() {
		assertEquals(0L, Motion.stagger(0))
		assertEquals(Motion.STAGGER_MILLIS * 3, Motion.stagger(3))
		assertEquals(Motion.STAGGER_MILLIS * Motion.STAGGER_CAP, Motion.stagger(100))
	}

	@Test
	fun colourMixInterpolatesChannels() {
		val mid = Motion.mix(Color(0, 0, 0, 0), Color(100, 200, 250, 254), 0.5)
		assertEquals(listOf(50, 100, 125, 127), listOf(mid.red, mid.green, mid.blue, mid.alpha))
		assertEquals(Color(100, 200, 255), Motion.mix(Color.BLACK, Color(100, 200, 255), 1.0))
	}
}
