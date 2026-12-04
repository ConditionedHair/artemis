package com.github.conditioner.artemis.loading

import org.junit.Assert.*
import org.junit.Test

class StartupProgressTest {
	@Test
	fun progressAdvancesOnlyAtRealMilestones() {
		val progress = StartupProgress(100)
		assertEquals("Starting Artemis", progress.label)
		assertEquals(.06, progress.fraction, 0.0)
		assertEquals(1000.0, progress.elapsedSeconds(1_000_000_000_100), 0.0)
		assertEquals(.06, progress.fraction, 0.0)
		val expected = listOf(.06, .14, .43, .69, .88)
		for (stage in expected.indices) {
			progress.advance(stage, 100)
			assertEquals(expected[stage], progress.fraction, 0.0)
			assertFalse(progress.complete)
		}
		assertEquals("Finishing up", progress.label)
		progress.finish()
		assertEquals(1.0, progress.fraction, 0.0)
		assertEquals("Ready when you are", progress.label)
		assertTrue(progress.complete)
	}

	@Test
	fun repeatedOrEarlierMilestonesNeverRegressProgress() {
		val progress = StartupProgress(0)
		progress.advance(3, 0)
		progress.advance(1, 0)
		progress.advance(3, 0)
		assertEquals(.69, progress.fraction, 0.0)
		assertEquals("Building your interface", progress.label)
		progress.finish()
		progress.advance(4, 0)
		assertEquals(1.0, progress.fraction, 0.0)
	}

	@Test
	fun animationTimeIsMonotonicRelativeToStartAndCannotBecomeNegative() {
		val progress = StartupProgress(1_000_000_000)
		assertEquals(0.0, progress.elapsedSeconds(0), 0.0)
		assertEquals(1.25, progress.elapsedSeconds(2_250_000_000), 0.0)
	}

	@Test
	fun everyVisualUsesOneMonotonicMilestoneTransitionWithoutWaitingToFinish() {
		val progress = StartupProgress(0)
		progress.advance(2, 1_000_000_000)
		assertEquals(.06, progress.displayedFraction(1_000_000_000), 0.0)
		assertEquals((.06 + .43) / 2, progress.displayedFraction(1_125_000_000), .000001)
		assertEquals(.43, progress.displayedFraction(1_250_000_000), 0.0)
		assertEquals(.43, progress.displayedFraction(99_000_000_000), 0.0)
		progress.advance(4, 1_125_000_000)
		val interrupted = progress.displayedFraction(1_125_000_000)
		assertEquals((.06 + .43) / 2, interrupted, .000001)
		assertTrue(progress.displayedFraction(1_200_000_000) > interrupted)
		progress.finish()
		assertEquals(1.0, progress.displayedFraction(1_200_000_001), 0.0)
	}

	@Test
	fun reducedMotionSnapsAllVisualsToTheSameMilestone() {
		val progress = StartupProgress(0)
		progress.advance(3, 1_000_000_000)
		assertEquals(.69, progress.displayedFraction(1_000_000_000, reducedMotion = true), 0.0)
	}

	@Test
	fun invalidStagesAreRejectedWithoutChangingProgress() {
		val progress = StartupProgress(0)
		for (stage in listOf(-1, 5, Int.MAX_VALUE)) {
			try {
				progress.advance(stage, 0)
				fail("Invalid milestone accepted")
			} catch (_: IllegalArgumentException) {
				assertEquals(.06, progress.fraction, 0.0)
			}
		}
	}
}
