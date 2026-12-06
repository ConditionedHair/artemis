package com.github.conditioner.artemis.perf

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class GuiDrawCallsTest {
	@Before
	fun resetCounters() {
		GuiDrawCalls.reset()
	}

	@Test
	fun countsAccumulateUntilTheFrameEnds() {
		GuiDrawCalls.record(GuiDrawCalls.Kind.STRING)
		GuiDrawCalls.record(GuiDrawCalls.Kind.STRING)
		GuiDrawCalls.record(GuiDrawCalls.Kind.RECTANGLE)
		assertEquals("Nothing is published mid-frame", 0, GuiDrawCalls.lastTotal)
		GuiDrawCalls.endFrame()
		assertEquals(3, GuiDrawCalls.lastTotal)
		assertEquals(2, GuiDrawCalls.last(GuiDrawCalls.Kind.STRING))
		assertEquals(1, GuiDrawCalls.last(GuiDrawCalls.Kind.RECTANGLE))
		assertEquals(0, GuiDrawCalls.last(GuiDrawCalls.Kind.ITEM))
	}

	@Test
	fun theNextFrameStartsEmptyAndPublishesItsOwnCounts() {
		GuiDrawCalls.record(GuiDrawCalls.Kind.ITEM)
		GuiDrawCalls.endFrame()
		GuiDrawCalls.endFrame()
		assertEquals(0, GuiDrawCalls.lastTotal)
		GuiDrawCalls.record(GuiDrawCalls.Kind.ARC)
		GuiDrawCalls.endFrame()
		assertEquals(1, GuiDrawCalls.last(GuiDrawCalls.Kind.ARC))
	}

	@Test
	fun resetClearsUnpublishedAndPublishedCounts() {
		GuiDrawCalls.record(GuiDrawCalls.Kind.HOTBAR)
		GuiDrawCalls.endFrame()
		GuiDrawCalls.reset()
		assertEquals(0, GuiDrawCalls.lastTotal)
		GuiDrawCalls.endFrame()
		assertEquals(0, GuiDrawCalls.last(GuiDrawCalls.Kind.HOTBAR))
	}
}
