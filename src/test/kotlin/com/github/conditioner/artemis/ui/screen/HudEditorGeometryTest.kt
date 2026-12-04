package com.github.conditioner.artemis.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Test

class HudEditorGeometryTest {
	@Test
	fun actionsCentreBelowAndFlipAboveAtBottomEdge() {
		assertEquals(HudEditorScreen.ActionBar(105.0, 124.0), HudEditorScreen.actionBar(100.0, 100.0, 40.0, 20.0, 450.0, 250.0))
		assertEquals(HudEditorScreen.ActionBar(5.0, 24.0), HudEditorScreen.actionBar(0.0, 0.0, 40.0, 20.0, 450.0, 250.0))
		assertEquals(HudEditorScreen.ActionBar(105.0, 210.0), HudEditorScreen.actionBar(100.0, 230.0, 40.0, 20.0, 450.0, 250.0))
	}

	@Test
	fun actionsStayOnScreenForTinyEmptyAndOversizedModules() {
		assertEquals(HudEditorScreen.ActionBar(0.0, 4.0), HudEditorScreen.actionBar(0.0, 0.0, 0.0, 0.0, 450.0, 250.0))
		assertEquals(HudEditorScreen.ActionBar(420.0, 0.0), HudEditorScreen.actionBar(440.0, 0.0, 100.0, 500.0, 450.0, 250.0))
		assertEquals(HudEditorScreen.ActionBar(0.0, 0.0), HudEditorScreen.actionBar(0.0, 0.0, 1.0, 1.0, 10.0, 10.0))
	}

	@Test
	fun actionHitRegionsExcludeGapAndOutsideEdges() {
		val bar = HudEditorScreen.ActionBar(10.0, 20.0)
		assertEquals(true, bar.contains(10.0, 20.0))
		assertEquals(true, bar.contains(25.0, 22.0))
		assertEquals(false, bar.contains(40.0, 22.0))
		assertEquals(false, bar.contains(12.0, 36.0))
		assertEquals(HudEditorScreen.ModuleAction.SETTINGS, bar.hit(12.0, 22.0))
		assertEquals(HudEditorScreen.ModuleAction.REMOVE, bar.hit(26.0, 22.0))
		for ((x, y) in listOf(24.0 to 22.0, 25.0 to 22.0, 38.0 to 22.0, 12.0 to 34.0, 10.0 to 22.0, 12.0 to 20.0)) {
			assertEquals(null, bar.hit(x, y))
		}
	}

	@Test
	fun closestNearbyEdgeWins() {
		assertEquals(21.0, HudEditorScreen.nearestSnap(listOf(19.5, 21.0, 50.0), 20.75), 0.0)
	}

	@Test
	fun snapRadiusIsStrictlyLessThanTwoPixels() {
		assertEquals(10.0, HudEditorScreen.nearestSnap(listOf(8.0, 12.0), 10.0), 0.0)
		assertEquals(11.99, HudEditorScreen.nearestSnap(listOf(11.99), 10.0), 0.0)
	}

	@Test
	fun noEdgesPreservePosition() {
		assertEquals(23.5, HudEditorScreen.nearestSnap(emptyList(), 23.5), 0.0)
	}

	@Test
	fun anchorUsesLeftMiddleAndRightScreenThirds() {
		assertEquals(0.0, HudEditorScreen.anchorCoordinate(0.1), 0.0)
		assertEquals(0.5, HudEditorScreen.anchorCoordinate(0.5), 0.0)
		assertEquals(1.0, HudEditorScreen.anchorCoordinate(0.9), 0.0)
		assertEquals(0.0, HudEditorScreen.anchorCoordinate(0.33333334f.toDouble()), 0.0)
		assertEquals(0.5, HudEditorScreen.anchorCoordinate(0.6666667f.toDouble()), 0.0)
	}
}
