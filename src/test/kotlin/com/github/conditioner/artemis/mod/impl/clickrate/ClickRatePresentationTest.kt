package com.github.conditioner.artemis.mod.impl.clickrate

import org.junit.Assert.*
import org.junit.Test

class ClickRatePresentationTest {
	private val both = ClickRateOptions(2, " | ", 0.0)

	@Test
	fun formatsEitherActionOrBothWithACustomOrEmptyDivider() {
		assertEquals("9 | 4", ClickRatePresentation.text(9, 4, both))
		assertEquals("9", ClickRatePresentation.text(9, 4, both.copy(button = 0)))
		assertEquals("4", ClickRatePresentation.text(9, 4, both.copy(button = 1)))
		assertEquals("9 / 4", ClickRatePresentation.text(9, 4, both.copy(divider = " / ")))
		assertEquals("94", ClickRatePresentation.text(9, 4, both.copy(divider = "")))
	}

	@Test
	fun refreshesEveryHundredMillisecondsButOptionsApplyImmediately() {
		val model = ClickRatePresentation()
		fun update(now: Long, options: ClickRateOptions = both) = model.update(now, 2, 1, null, null, options)
		assertEquals("0 | 0", model.update(0, 0, 0, null, null, both).text)
		assertEquals("0 | 0", update(99_999_999).text)
		assertEquals("2 | 1", update(100_000_000).text)
		assertEquals("1", update(100_000_001, both.copy(button = 1)).text)
		assertTrue(update(60_000_000_000).visible)
	}

	@Test
	fun inactivityUsesOnlySelectedActionsAndChangingTimeoutRestartsGracePeriod() {
		val model = ClickRatePresentation()
		val left = both.copy(button = 0, hideAfter = 2.0)
		assertTrue(model.update(0, 0, 0, null, null, left).visible)
		assertTrue(model.update(2_000_000_000, 0, 0, null, null, left).visible)
		assertFalse(model.update(2_000_000_001, 0, 1, null, 2_000_000_001, left).visible)
		assertTrue(model.update(3_000_000_000, 1, 0, 3_000_000_000, null, left).visible)
		// The press remains relevant after its one-second CPS window expires.
		assertTrue(model.update(4_500_000_000, 0, 0, 3_000_000_000, null, left).visible)
		assertFalse(model.update(5_000_000_001, 0, 0, 3_000_000_000, null, left).visible)
		assertTrue(model.update(6_000_000_000, 0, 0, null, null, left.copy(hideAfter = 1.0)).visible)
	}

	@Test
	fun rightAndBothModesWakeOnTheirSelectedAction() {
		for (button in 1..2) {
			val model = ClickRatePresentation()
			val options = both.copy(button = button, hideAfter = 1.0)
			model.update(0, 0, 0, null, null, options)
			assertTrue(model.update(2_000_000_000, 0, 1, null, 2_000_000_000, options).visible)
			assertFalse(model.update(3_000_000_001, 0, 0, null, 2_000_000_000, options).visible)
		}
	}
}
