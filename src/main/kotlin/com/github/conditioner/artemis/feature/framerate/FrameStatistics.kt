package com.github.conditioner.artemis.feature.framerate

import java.util.ArrayDeque
import kotlin.math.ceil

/** Render-thread sampler. Windows are duration-based, not tick- or FPS-counter-based. */
internal class FrameStatistics {
    private class Window(private val duration: Long) {
        private data class Sample(val completed: Long, val nanos: Long)

        private val frames = ArrayDeque<Sample>()
        var sum = 0L
            private set

        fun add(now: Long, nanos: Long) {
            frames.addLast(Sample(now, nanos))
            sum += nanos
            while (now - frames.first.completed >= duration) sum -= frames.removeFirst().nanos
        }

        fun sorted() =
            LongArray(frames.size).also { result ->
                frames.forEachIndexed { index, sample -> result[index] = sample.nanos }
                result.sort()
            }
    }

    private val recent = Window(1_000_000_000L)
    private val history = Window(10_000_000_000L)
    private var previous: Long? = null
    private var lastSample: Long? = null
    private var lastLows: Long? = null
    private var low1 = 0.0
    private var low01 = 0.0
    var latest = FrameData()
        private set

    var baseline = 0.0
        private set

    fun record(now: Long, needLows: Boolean) {
        val elapsed = previous?.let { now - it }
        previous = now
        if (elapsed == null || elapsed <= 0) return
        recent.add(now, elapsed)
        history.add(now, elapsed)
        if (lastSample?.let { now - it < 100_000_000L } == true) return
        lastSample = now
        val sorted = recent.sorted()
        if (sorted.size < 2) return
        if (needLows && lastLows?.let { now - it < 1_000_000_000L } != true) {
            val lows = history.sorted()
            fun low(fraction: Double): Double {
                val count = ceil(lows.size * fraction).toInt().coerceAtLeast(1)
                var total = 0.0
                for (i in lows.size - count until lows.size) total += lows[i]
                return total / count
            }
            low1 = low(0.01)
            low01 = low(0.001)
            lastLows = now
        }
        fun percentile(p: Double): Double {
            val index = sorted.lastIndex * p
            val lower = index.toInt()
            val upper = (lower + 1).coerceAtMost(sorted.lastIndex)
            return sorted[lower].toDouble() + (sorted[upper] - sorted[lower]) * (index - lower)
        }
        // Match Evergreen's consistency metric (not standard deviation).
        val consistency = (sorted.last() - sorted.first()).toDouble() / sorted.size / recent.sum
        latest =
            FrameData(
                recent.sum.toDouble() / sorted.size,
                percentile(0.5),
                percentile(0.95),
                percentile(0.99),
                low1,
                low01,
                (1 - consistency) * 100,
            )
        val fps = latest.averageFps
        if (fps > 0) baseline = if (baseline <= 0) fps else baseline + (fps - baseline) * 0.004
    }
}

internal data class FrameData(
    val mean: Double = 0.0,
    val median: Double = 0.0,
    val p95: Double = 0.0,
    val p99: Double = 0.0,
    val low1: Double = 0.0,
    val low01: Double = 0.0,
    val consistencyPercent: Double = 100.0,
) {
    private fun fps(nanos: Double) = if (nanos > 0) 1_000_000_000.0 / nanos else 0.0

    val averageFps
        get() = fps(mean)

    val medianFps
        get() = fps(median)

    val p95Fps
        get() = fps(p95)

    val p99Fps
        get() = fps(p99)

    val low1Fps
        get() = fps(low1)

    val low01Fps
        get() = fps(low01)

    companion object {
        val PREVIEW =
            FrameData(
                7_142_857.0,
                7_092_198.0,
                8_000_000.0,
                9_000_000.0,
                9_500_000.0,
                12_000_000.0,
                92.0,
            )
    }
}
