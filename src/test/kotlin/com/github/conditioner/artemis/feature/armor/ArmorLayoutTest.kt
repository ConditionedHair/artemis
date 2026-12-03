package com.github.conditioner.artemis.feature.armor

import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class ArmorLayoutTest {
    @Test
    fun evergreenDefaultIsFiveHorizontalIconsWithFivePixelGaps() {
        val layout = ArmorLayout.measure(List(5) { 0.0 }, 9.0, true, false, 5.0, 1)
        assertEquals(100.0, layout.width, 0.0)
        assertEquals(16.0, layout.height, 0.0)
        assertEquals(listOf(0.0, 21.0, 42.0, 63.0, 84.0), layout.slots.map { it.iconX })
    }

    @Test
    fun emptyHasNoBoundsRegardlessOfStyle() {
        for (vanilla in listOf(false, true)) {
            val result = ArmorLayout.measure(emptyList(), 9.0, true, vanilla, 5.0, 0)
            assertEquals(0.0, result.width, 0.0)
            assertEquals(0.0, result.height, 0.0)
        }
    }

    @Test
    fun allOrientationsAndTextPositionsEncloseIconsAndLabels() {
        val labels = listOf(120.0, 0.0, 35.0, 60.0, 85.0)
        for (vanilla in listOf(false, true)) for (horizontal in
            listOf(false, true)) for (position in 0..3) {
            val result = ArmorLayout.measure(labels, 9.0, horizontal, vanilla, 5.0, position)
            result.slots.forEachIndexed { i, slot ->
                assertTrue(slot.iconX >= 0 && slot.iconY >= 0)
                assertTrue(slot.iconX + 16 <= result.width + 0.001)
                assertTrue(slot.iconY + 16 <= result.height + 0.001)
                if (labels[i] > 0) {
                    assertTrue(slot.textX >= 0 && slot.textY >= 0)
                    assertTrue(slot.textX + labels[i] <= result.width + 0.001)
                    assertTrue(slot.textY + 9 <= result.height + 0.001)
                }
            }
        }
    }

    @Test
    fun verticalRightTextAlignsIconsAndLeftTextAlignsTheirRightEdges() {
        for (position in 0..1) {
            val result = ArmorLayout.measure(listOf(20.0, 60.0), 9.0, false, false, 5.0, position)
            assertEquals(result.slots[0].iconX, result.slots[1].iconX, 0.0)
        }
    }

    @Test
    fun vanillaIgnoresCustomSpacingAndKeepsLabelsOutsideStrip() {
        for (horizontal in listOf(false, true)) for (position in 0..3) {
            val result =
                ArmorLayout.measure(listOf(50.0, 25.0), 9.0, horizontal, true, 0.0, position)
            assertEquals(
                result,
                ArmorLayout.measure(listOf(50.0, 25.0), 9.0, horizontal, true, 20.0, position),
            )
            result.slots.forEach {
                if (horizontal)
                    assertTrue(it.textY + 9 <= result.stripY || it.textY >= result.stripY + 22)
                else assertTrue(it.textX < result.stripX || it.textX >= result.stripX + 22)
            }
        }
    }

    @Test
    fun durabilityColorInterpolatesAllChannelsAndClamps() {
        val empty = Color(255, 0, 0, 0)
        val full = Color(0, 100, 200, 200)
        assertEquals(empty, ArmorHud.interpolate(empty, full, -1))
        assertEquals(full, ArmorHud.interpolate(empty, full, 101))
        assertEquals(Color(128, 50, 100, 100), ArmorHud.interpolate(empty, full, 50))
    }
}
