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
		assertEquals(HudEditorScreen.ActionBar(0.0, 0.0, 1.0 / 3), HudEditorScreen.actionBar(0.0, 0.0, 1.0, 1.0, 10.0, 10.0))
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
	fun dockIsCompactBottomCentredWithSeparateActionsAndInertPadding() {
		val chrome = HudEditorScreen.chromeLayout(450.0, 250.0)
		assertEquals(HudEditorScreen.ChromeRect(139.0, 204.0, 172.0, 34.0), chrome.dock)
		assertEquals(HudEditorScreen.DockAction.MODULES, chrome.hit(145.0, 210.0))
		assertEquals(HudEditorScreen.DockAction.DONE, chrome.hit(245.0, 210.0))
		assertEquals(null, chrome.hit(139.0, 204.0))
		assertEquals(null, chrome.hit(239.0, 210.0))
		assertEquals(null, chrome.hit(305.0, 210.0))
		assertEquals(null, chrome.hit(145.0, 232.0))
	}

	@Test
	fun allChromeFitsNarrowShortAndZeroViewports() {
		for ((width, height) in listOf(450.0 to 250.0, 120.0 to 80.0, 10.0 to 10.0, 200.0 to 15.0, 0.0 to 0.0)) {
			val chrome = HudEditorScreen.chromeLayout(width, height)
			val rects = listOf(chrome.header, chrome.dock) + HudEditorScreen.DockAction.entries.map(chrome::action)
			for (rect in rects) {
				assertEquals(true, rect.x >= -1e-9 && rect.y >= -1e-9)
				assertEquals(true, rect.x + rect.width <= width + 1e-9)
				assertEquals(true, rect.y + rect.height <= height + 1e-9)
			}
			val bar = HudEditorScreen.actionBar(0.0, 0.0, 100.0, 100.0, width, height)
			assertEquals(true, bar.x + 30.0 * bar.scale <= width + 1e-9)
			assertEquals(true, bar.y + 16.0 * bar.scale <= height + 1e-9)
		}
	}

	@Test
	fun scaledDockAndToolbarUseTheSameActionRegionsAsTheirPaint() {
		val chrome = HudEditorScreen.chromeLayout(100.0, 60.0)
		for (action in HudEditorScreen.DockAction.entries) {
			val rect = chrome.action(action)
			assertEquals(action, chrome.hit(rect.x + rect.width / 2, rect.y + rect.height / 2))
		}
		val bar = HudEditorScreen.actionBar(0.0, 0.0, 1.0, 1.0, 15.0, 8.0)
		assertEquals(0.5, bar.scale, 0.0)
		assertEquals(HudEditorScreen.ModuleAction.SETTINGS, bar.hit(bar.x + 4.0 * bar.scale, bar.y + 4.0 * bar.scale))
		assertEquals(HudEditorScreen.ModuleAction.REMOVE, bar.hit(bar.x + 20.0 * bar.scale, bar.y + 4.0 * bar.scale))
		assertEquals(null, bar.hit(bar.x + 15.0 * bar.scale, bar.y + 4.0 * bar.scale))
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
