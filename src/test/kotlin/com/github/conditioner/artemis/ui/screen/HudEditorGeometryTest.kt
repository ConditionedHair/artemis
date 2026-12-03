package com.github.conditioner.artemis.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Test

class HudEditorGeometryTest {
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
