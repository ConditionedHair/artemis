package com.github.conditioner.artemis.feature.framerate

import java.awt.Color
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

internal data class FrameRateOptions(
    val template: String = "#fps",
    val accuracy: Int = 0,
    val trailingZeros: Boolean = true,
    val updateSeconds: Double = 1.0,
    val colorByValue: Boolean = false,
    val minimumQuality: Double = 0.0,
    val maximumQuality: Double = 100.0,
    val hideAbove: Int = 0,
    val alpha: Int = 255,
)

internal data class FrameRateDisplay(
    val text: String,
    val visible: Boolean = true,
    val color: Color? = null,
)

/** Text, colour and visibility share a cadence; changing settings bypasses the timer. */
internal class FrameRateCache {
    private var previous: FrameRateOptions? = null
    private var lastUpdate: Long? = null
    var display = FrameRateDisplay("0")
        private set

    fun update(now: Long, fps: Int, data: FrameData, baseline: Double, options: FrameRateOptions) {
        val interval = (options.updateSeconds.coerceIn(0.0, 5.0) * 1_000_000_000).toLong()
        if (previous == options && lastUpdate?.let { now - it < interval } == true) return
        previous = options
        lastUpdate = now
        display = present(fps, data, baseline, options)
    }

    companion object {
        fun present(fps: Int, data: FrameData, baseline: Double, options: FrameRateOptions) =
            FrameRateDisplay(
                FrameRatePresentation.format(
                    options.template,
                    fps,
                    data,
                    options.accuracy,
                    options.trailingZeros,
                ),
                FrameRatePresentation.visible(
                    fps,
                    baseline,
                    options.minimumQuality,
                    options.maximumQuality,
                    options.hideAbove,
                ),
                if (options.colorByValue && baseline > 0)
                    FrameRatePresentation.color(fps, baseline, options.alpha)
                else null,
            )
    }
}

/** Pure formatting/visibility policy, independent of Minecraft and the settings UI. */
internal object FrameRatePresentation {
    private val tokens = Regex("#(?:low01|low1|fps|avg|med|p50|p95|p99|cst)")
    private val colors = arrayOf(Color(0x1B7F3B), Color(0x55DD55), Color(0xFFD24A), Color(0xFF5555))

    fun format(
        template: String,
        fps: Int,
        data: FrameData,
        accuracy: Int,
        trailingZeros: Boolean,
    ): String {
        val digits = accuracy.coerceIn(0, 8)
        val pattern =
            "0" + if (digits > 0) "." + (if (trailingZeros) "0" else "#").repeat(digits) else ""
        val formatter = DecimalFormat(pattern, DecimalFormatSymbols(Locale.ROOT))
        return tokens.replace(template) { match ->
            val value =
                when (match.value) {
                    "#fps" -> fps.toDouble()
                    "#avg" -> data.averageFps
                    "#med",
                    "#p50" -> data.medianFps
                    "#p95" -> data.p95Fps
                    "#p99" -> data.p99Fps
                    "#low1" -> data.low1Fps
                    "#low01" -> data.low01Fps
                    else -> data.consistencyPercent
                }
            formatter.format(value)
        }
    }

    fun quality(fps: Int, baseline: Double): Double =
        if (baseline <= 0) 1.0 else ((fps - baseline * 0.5) / (baseline * 0.5)).coerceIn(0.0, 1.0)

    fun visible(
        fps: Int,
        baseline: Double,
        minimum: Double,
        maximum: Double,
        hideAbove: Int,
    ): Boolean {
        if (hideAbove > 0 && fps > hideAbove) return false
        if (baseline <= 0) return true
        val low = minOf(minimum, maximum).coerceIn(0.0, 100.0)
        val high = maxOf(minimum, maximum).coerceIn(0.0, 100.0)
        return quality(fps, baseline) * 100 in low..high
    }

    fun color(fps: Int, baseline: Double, alpha: Int): Color {
        val position = (1 - quality(fps, baseline)) * colors.lastIndex
        val index = position.toInt().coerceAtMost(colors.lastIndex - 1)
        val fraction = position - index
        fun channel(get: (Color) -> Int): Int =
            (get(colors[index]) + (get(colors[index + 1]) - get(colors[index])) * fraction).toInt()
        return Color(
            channel { it.red },
            channel { it.green },
            channel { it.blue },
            alpha.coerceIn(0, 255),
        )
    }
}
