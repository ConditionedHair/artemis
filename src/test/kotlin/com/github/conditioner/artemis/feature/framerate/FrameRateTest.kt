package com.github.conditioner.artemis.feature.framerate

import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class FrameRateTest {
    @Test
    fun allTokensAndRepeatedAliasesAreFormatted() {
        val data =
            FrameData(
                10_000_000.0,
                5_000_000.0,
                20_000_000.0,
                25_000_000.0,
                40_000_000.0,
                50_000_000.0,
                92.0,
            )
        assertEquals(
            "144 100 200 200 50 40 25 20 92 144 #unknown",
            FrameRatePresentation.format(
                "#fps #avg #med #p50 #p95 #p99 #low1 #low01 #cst #fps #unknown",
                144,
                data,
                0,
                true,
            ),
        )
    }

    @Test
    fun accuracyAndTrailingZerosApplyToEveryNumber() {
        val data = FrameData(mean = 3_000_000.0)
        assertEquals("60.00 333.33", FrameRatePresentation.format("#fps #avg", 60, data, 2, true))
        assertEquals("60 333.33", FrameRatePresentation.format("#fps #avg", 60, data, 2, false))
        assertEquals("0", FrameRatePresentation.format("#avg", 0, FrameData(), 0, false))
        assertEquals("", FrameRatePresentation.format("", 0, data, 0, true))
    }

    @Test
    fun visibilityUsesInclusiveQualityRangeAndStrictFpsThreshold() {
        assertTrue(FrameRatePresentation.visible(100, 100.0, 0.0, 100.0, 100))
        assertFalse(FrameRatePresentation.visible(101, 100.0, 0.0, 100.0, 100))
        assertTrue(FrameRatePresentation.visible(75, 100.0, 50.0, 50.0, 0))
        assertFalse(FrameRatePresentation.visible(74, 100.0, 50.0, 100.0, 0))
        assertTrue(FrameRatePresentation.visible(75, 100.0, 100.0, 0.0, 0))
        assertTrue(FrameRatePresentation.visible(1, 0.0, 90.0, 100.0, 0))
        assertFalse(FrameRatePresentation.visible(101, 0.0, 90.0, 100.0, 100))
    }

    @Test
    fun gradientMatchesEvergreenStopsAndRetainsOpacity() {
        assertEquals(Color(0x1B, 0x7F, 0x3B, 80), FrameRatePresentation.color(100, 100.0, 80))
        assertEquals(Color(0xFF, 0x55, 0x55, 80), FrameRatePresentation.color(50, 100.0, 80))
        assertEquals(
            FrameRatePresentation.color(50, 100.0, 80),
            FrameRatePresentation.color(0, 100.0, 80),
        )
        assertEquals(
            FrameRatePresentation.color(100, 100.0, 80),
            FrameRatePresentation.color(200, 100.0, 80),
        )
    }

    @Test
    fun displayCadenceCachesEverythingAndSettingsChangesAreImmediate() {
        val cache = FrameRateCache()
        val options = FrameRateOptions(colorByValue = true, hideAbove = 100)
        cache.update(0, 60, FrameData(), 100.0, options)
        val first = cache.display
        cache.update(999_999_999, 144, FrameData(), 100.0, options)
        assertEquals(first, cache.display)
        cache.update(1_000_000_000, 144, FrameData(), 100.0, options)
        assertEquals("144", cache.display.text)
        assertFalse(cache.display.visible)
        cache.update(
            1_000_000_001,
            144,
            FrameData(),
            100.0,
            options.copy(template = "#fps FPS", hideAbove = 0),
        )
        assertEquals("144 FPS", cache.display.text)
        assertTrue(cache.display.visible)
    }

    @Test
    fun zeroIntervalUpdatesEveryFrameAndUnknownBaselineUsesConfiguredColor() {
        val cache = FrameRateCache()
        val options = FrameRateOptions(updateSeconds = 0.0, colorByValue = true)
        cache.update(0, 60, FrameData(), 0.0, options)
        assertNull(cache.display.color)
        cache.update(1, 120, FrameData(), 0.0, options)
        assertEquals("120", cache.display.text)
    }

    @Test
    fun stableRenderSamplesProduceExpectedStatisticsNotTickRate() {
        val stats = FrameStatistics()
        stats.record(0, true)
        for (i in 1..200) stats.record(i * 10_000_000L, true)
        val data = stats.latest
        assertEquals(100.0, data.averageFps, 0.0001)
        assertEquals(100.0, data.medianFps, 0.0001)
        assertEquals(100.0, data.p95Fps, 0.0001)
        assertEquals(100.0, data.p99Fps, 0.0001)
        assertEquals(100.0, data.low1Fps, 0.0001)
        assertEquals(100.0, data.low01Fps, 0.0001)
        assertEquals(100.0, data.consistencyPercent, 0.0001)
        assertEquals(100.0, stats.baseline, 0.0001)
    }

    @Test
    fun lowsAverageSlowestFramesAndUseTenSecondHistory() {
        val stats = FrameStatistics()
        var now = 0L
        stats.record(now, false)
        for (i in 1..1000) {
            now +=
                when (i) {
                    100 -> 100_000_000L
                    200 -> 50_000_000L
                    else -> 1_000_000L
                }
            stats.record(now, false)
        }
        assertEquals(0.0, stats.latest.low1Fps, 0.0)
        now += 100_000_000L
        stats.record(now, true)
        // ceil(1001 * .01) = 11, ceil(1001 * .001) = 2.
        assertEquals(1e9 / (258_000_000.0 / 11), stats.latest.low1Fps, 0.0001)
        assertEquals(10.0, stats.latest.low01Fps, 0.0001)
        // Flush both windows with steady frames, then request fresh lows.
        repeat(1200) {
            now += 10_000_000L
            stats.record(now, true)
        }
        assertEquals(100.0, stats.latest.low1Fps, 0.0001)
        assertEquals(100.0, stats.latest.low01Fps, 0.0001)
    }

    @Test
    fun unevenEvenAndOddSamplesHaveTrueMedianAndInterpolatedPercentiles() {
        fun sample(vararg durations: Long): FrameData {
            val stats = FrameStatistics()
            var now = 0L
            stats.record(now, false)
            for (duration in durations) {
                now += duration
                stats.record(now, false)
            }
            return stats.latest
        }
        val even = sample(10_000_000, 100_000_000)
        assertEquals(55_000_000.0, even.median, 0.0)
        assertEquals(95_500_000.0, even.p95, 0.001)
        assertEquals(99_100_000.0, even.p99, 0.001)
        val odd = sample(10_000_000, 20_000_000, 100_000_000)
        assertEquals(20_000_000.0, odd.median, 0.0)
        assertEquals(92_000_000.0, odd.p95, 0.001)
    }

    @Test
    fun longHitchRemainsInLowsUntilTenSecondsAfterItsCompletion() {
        val stats = FrameStatistics()
        var now = 0L
        stats.record(now, true)
        now += 2_000_000_000L
        stats.record(now, true)
        repeat(900) {
            now += 10_000_000L
            stats.record(now, true)
        }
        assertEquals(0.5, stats.latest.low01Fps, 0.0001)
        repeat(200) {
            now += 10_000_000L
            stats.record(now, true)
        }
        assertEquals(100.0, stats.latest.low01Fps, 0.0001)
    }

    @Test
    fun coldStartAndDuplicateTimestampsStayFinite() {
        val stats = FrameStatistics()
        stats.record(0, true)
        stats.record(0, true)
        assertEquals(0.0, stats.baseline, 0.0)
        stats.record(10_000_000, true)
        stats.record(200_000_000, true)
        assertTrue(stats.latest.averageFps.isFinite())
        assertTrue(stats.latest.p99Fps.isFinite())
    }

    @Test
    fun previewIsRepresentativeAndIndependentOfLiveStatistics() {
        val preview =
            FrameRateCache.present(
                141,
                FrameData.PREVIEW,
                144.0,
                FrameRateOptions(template = "#fps #avg #low1 #low01 #cst"),
            )
        assertEquals("141 140 105 83 92", preview.text)
    }
}
