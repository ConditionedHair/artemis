package com.github.conditioner.artemis.feature.potions

import org.junit.Assert.*
import org.junit.Test

class PotionLayoutTest {
    private val speed = PotionEntry(1, "Speed", 2400, icon = 0)
    private val strength = PotionEntry(5, "Strength", 900, 1, 5)
    private val poison = PotionEntry(19, "Poison", 160, icon = 6, harmful = true)
    private val options = PotionLayout.Options()

    private fun measure(text: String) = text.replace(Regex("§."), "").length * 6.0

    private fun layout(entries: List<PotionEntry>, settings: PotionLayout.Options = options) =
        PotionLayout.layout(entries, settings, 9.0, ::measure)

    @Test
    fun dummyEffectsAreLazyEditorOnlyAndNeverReplaceRealEffects() {
        var calls = 0
        val dummy = {
            calls++
            listOf(speed, strength, poison)
        }
        assertTrue(PotionLayout.select(emptyList(), false, dummy).isEmpty())
        assertEquals(0, calls)
        assertEquals(3, PotionLayout.select(emptyList(), true, dummy).size)
        assertEquals(1, calls)
        assertEquals(listOf(poison), PotionLayout.select(listOf(poison), true, dummy))
        assertEquals(1, calls)
        val selected = PotionLayout.select(listOf(poison), true, dummy)
        assertTrue(layout(selected, options.copy(harmful = false)).rows.isEmpty())
        assertEquals(1, calls)
    }

    @Test
    fun defaultsPreserveOriginalRowsAndCoordinates() {
        val result = layout(listOf(speed, strength, poison))
        assertEquals(75.0, result.height, 0.0)
        assertEquals(27.0 + measure("Strength II"), result.width, 0.0)
        assertEquals(listOf(2.0, 27.0, 52.0), result.rows.map { it.name!!.y })
        assertEquals(22.0, result.rows.first().name!!.x, 0.0)
        assertEquals(13.0, result.rows.first().duration!!.y, 0.0)
        assertEquals(2.0, result.rows.first().icon!!.x, 0.0)
    }

    @Test
    fun namesSupportPlaceholdersCaseFormattingAndAllAmplifierLevels() {
        assertEquals("Speed I", PotionLayout.name(speed, options))
        assertEquals("Speed IV", PotionLayout.name(speed.copy(amplifier = 3), options))
        assertEquals("Speed CCLVI", PotionLayout.name(speed.copy(amplifier = 255), options))
        assertEquals(
            "§l[STRENGTH] 2",
            PotionLayout.name(
                strength,
                options.copy(
                    customName = "[#effect]",
                    case = 1,
                    arabic = true,
                    nameFormatting = "§l",
                ),
            ),
        )
        assertEquals("speed", PotionLayout.name(speed, options.copy(case = 2, amplifier = false)))
        assertEquals("", PotionLayout.name(speed, options.copy(customName = "")))
    }

    @Test
    fun durationsAreTickBasedAndPermanentDurationsAreNotCountdowns() {
        assertEquals("2:00", PotionLayout.duration(speed))
        assertEquals("0:00", PotionLayout.duration(speed.copy(ticks = -1)))
        assertEquals("0:59", PotionLayout.duration(speed.copy(ticks = 1199)))
        assertEquals("**:**", PotionLayout.duration(speed.copy(permanent = true)))
    }

    @Test
    fun sortingIsStableAndCanBeReversed() {
        val entries = listOf(strength, speed, poison)
        assertEquals(entries, PotionLayout.effects(entries, options))
        assertEquals(
            listOf(poison, speed, strength),
            PotionLayout.effects(entries, options.copy(sorting = 1)),
        )
        assertEquals(
            listOf(poison, strength, speed),
            PotionLayout.effects(entries, options.copy(sorting = 2)),
        )
        assertEquals(
            listOf(strength, speed, poison),
            PotionLayout.effects(entries, options.copy(sorting = 3)),
        )
        assertEquals(
            entries.reversed(),
            PotionLayout.effects(entries, options.copy(reversed = true)),
        )
        val permanent = speed.copy(permanent = true)
        assertEquals(
            listOf(strength, permanent),
            PotionLayout.effects(listOf(permanent, strength), options.copy(sorting = 2)),
        )
    }

    @Test
    fun filtersCombineCategoriesAmbientAndPermanent() {
        val entries = listOf(speed, strength.copy(ambient = true), poison.copy(permanent = true))
        assertEquals(
            listOf(speed),
            PotionLayout.effects(entries, options.copy(ambient = false, harmful = false)),
        )
        assertEquals(
            listOf(entries[2]),
            PotionLayout.effects(entries, options.copy(finite = false)),
        )
        assertEquals(
            listOf(entries[1]),
            PotionLayout.effects(entries, options.copy(nonambient = false)),
        )
        assertTrue(
            PotionLayout.effects(entries, options.copy(beneficial = false, harmful = false))
                .isEmpty()
        )
        assertTrue(
            PotionLayout.effects(entries, options.copy(finite = false, permanent = false)).isEmpty()
        )
    }

    @Test
    fun hiddenComponentsCollapseAndEmptyHudHasZeroBounds() {
        val result = layout(listOf(speed), options.copy(icon = false, duration = false))
        assertNull(result.rows.single().icon)
        assertNull(result.rows.single().duration)
        assertEquals(2.0, result.rows.single().name!!.x, 0.0)
        assertEquals(14.0, result.height, 0.0)
        for (entries in listOf(emptyList(), listOf(speed))) {
            val empty = layout(entries, options.copy(icon = false, name = false, duration = false))
            assertEquals(0.0, empty.width, 0.0)
            assertEquals(0.0, empty.height, 0.0)
        }
        assertTrue(
            layout(listOf(speed.copy(icon = null)), options.copy(name = false, duration = false))
                .rows
                .isEmpty()
        )
    }

    @Test
    fun layoutsPlaceComponentsInsideMeasuredBoundsIncludingLongDurations() {
        val entries =
            listOf(
                speed.copy(name = "A", ticks = Int.MAX_VALUE),
                strength,
                poison.copy(icon = null),
            )
        for (mode in 0..2) for (horizontal in listOf(false, true)) for (alignment in 0..2) {
            val result =
                layout(
                    entries,
                    options.copy(mode = mode, horizontal = horizontal, alignment = alignment),
                )
            for (row in result.rows) {
                for (part in listOfNotNull(row.name, row.duration, row.icon)) {
                    assertTrue(part.x >= 0 && part.y >= 0)
                    assertTrue(
                        part.x + (if (part.icon != null) 18.0 else measure(part.text)) <=
                            result.width
                    )
                    assertTrue(part.y + (if (part.icon != null) 18.0 else 9.0) <= result.height)
                }
            }
        }
    }

    @Test
    fun singleLineStackedAndHorizontalModesHaveDistinctGeometry() {
        val full = layout(listOf(speed)).rows.single()
        val single = layout(listOf(speed), options.copy(mode = 1)).rows.single()
        assertEquals(single.name!!.y, single.duration!!.y, 0.0)
        assertTrue(single.duration.x > single.name.x)
        assertTrue(full.duration!!.y > full.name!!.y)
        val stacked = layout(listOf(speed), options.copy(mode = 2)).rows.single()
        assertTrue(stacked.name!!.y >= stacked.icon!!.y + 18)
        val horizontal = layout(listOf(speed, strength), options.copy(horizontal = true))
        assertTrue(horizontal.rows[1].icon!!.x > horizontal.rows[0].icon!!.x)
        assertEquals(horizontal.rows[0].name!!.y, horizontal.rows[1].name!!.y, 0.0)
    }

    @Test
    fun blinkingIsDisabledInEditorAndDoesNotBlinkPermanentOrLongEffects() {
        assertTrue(PotionLayout.blinkHidden(poison, 10.0, 750, false))
        assertFalse(PotionLayout.blinkHidden(poison, 10.0, 250, false))
        assertFalse(PotionLayout.blinkHidden(poison, 10.0, 750, true))
        assertFalse(PotionLayout.blinkHidden(poison.copy(permanent = true), 10.0, 750, false))
        assertFalse(PotionLayout.blinkHidden(speed, 10.0, 750, false))
        assertFalse(PotionLayout.blinkHidden(poison, 0.0, 750, false))
    }
}
