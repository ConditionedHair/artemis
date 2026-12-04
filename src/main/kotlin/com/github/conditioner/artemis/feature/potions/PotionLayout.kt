package com.github.conditioner.artemis.feature.potions

import java.util.Locale

/** Immutable game-independent inputs. No dummy effect is ever added to the player. */
internal data class PotionEntry(
    val id: Int,
    val name: String,
    val ticks: Int,
    val amplifier: Int = 0,
    val icon: Int? = null,
    val harmful: Boolean = false,
    val ambient: Boolean = false,
    val permanent: Boolean = false,
)

internal object PotionLayout {
    data class Options(
        val mode: Int = 0,
        val horizontal: Boolean = false,
        val alignment: Int = 0,
        val spacing: Double = 5.0,
        val iconSpacing: Double = 2.0,
        val sorting: Int = 0,
        val reversed: Boolean = false,
        val icon: Boolean = true,
        val name: Boolean = true,
        val duration: Boolean = true,
        val amplifier: Boolean = true,
        val arabic: Boolean = false,
        val customName: String = "#effect",
        val case: Int = 0,
        val nameFormatting: String = "",
        val durationFormatting: String = "",
        val beneficial: Boolean = true,
        val harmful: Boolean = true,
        val ambient: Boolean = true,
        val nonambient: Boolean = true,
        val finite: Boolean = true,
        val permanent: Boolean = true,
    )

    data class Part(val x: Double, val y: Double, val text: String = "", val icon: Int? = null)

    data class Row(val effect: PotionEntry, val name: Part?, val duration: Part?, val icon: Part?)

    data class Layout(val rows: List<Row>, val width: Double, val height: Double)

    /** Select before filtering: hiding all real effects must not unexpectedly show fake ones. */
    fun select(active: List<PotionEntry>, preview: Boolean, dummy: () -> List<PotionEntry>) =
        if (preview && active.isEmpty()) dummy() else active

    fun effects(entries: List<PotionEntry>, options: Options): List<PotionEntry> {
        val filtered = entries.filter {
            (if (it.harmful) options.harmful else options.beneficial) &&
                (if (it.ambient) options.ambient else options.nonambient) &&
                (if (it.permanent) options.permanent else options.finite)
        }
        val sorted =
            when (options.sorting) {
                1 -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                2 -> filtered.sortedBy { if (it.permanent) Int.MAX_VALUE else it.ticks }
                3 -> filtered.sortedByDescending { it.amplifier }
                4 -> filtered.sortedBy { it.harmful }
                5 -> filtered.sortedBy { it.ambient }
                else -> filtered
            }
        return if (options.reversed) sorted.asReversed() else sorted
    }

    fun name(effect: PotionEntry, options: Options): String {
        val base = options.customName.replace("#effect", effect.name)
        val cased =
            when (options.case) {
                1 -> base.uppercase(Locale.ROOT)
                2 -> base.lowercase(Locale.ROOT)
                else -> base
            }
        val suffix =
            if (!options.amplifier || cased.isEmpty()) ""
            else {
                val level = effect.amplifier.coerceIn(0, 255) + 1
                " " + if (options.arabic) level.toString() else roman(level)
            }
        return if (cased.isEmpty()) "" else options.nameFormatting + cased + suffix
    }

    fun duration(effect: PotionEntry): String {
        if (effect.permanent) return "**:**"
        val seconds = effect.ticks.coerceAtLeast(0) / 20
        return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
    }

    private fun roman(level: Int): String {
        var remaining = level
        return buildString {
            for ((value, symbol) in
                listOf(
                    100 to "C",
                    90 to "XC",
                    50 to "L",
                    40 to "XL",
                    10 to "X",
                    9 to "IX",
                    5 to "V",
                    4 to "IV",
                    1 to "I",
                )) {
                while (remaining >= value) {
                    append(symbol)
                    remaining -= value
                }
            }
        }
    }

    /** Blinking only changes visibility, never measurement, sorting or editor hit boxes. */
    fun blinkHidden(
        effect: PotionEntry,
        thresholdSeconds: Double,
        nowMillis: Long,
        preview: Boolean,
    ): Boolean =
        !preview &&
            !effect.permanent &&
            thresholdSeconds > 0 &&
            effect.ticks <= thresholdSeconds * 20 &&
            nowMillis % 1000 >= 500

    fun layout(
        entries: List<PotionEntry>,
        options: Options,
        fontHeight: Double,
        measure: (String) -> Double,
    ): Layout {
        data class Cell(
            val effect: PotionEntry,
            val name: String,
            val duration: String,
            val icon: Int?,
            val width: Double,
            val height: Double,
        )
        val lineGap = 2.0
        val cells =
            effects(entries, options).mapNotNull { effect ->
                val name = if (options.name) name(effect, options) else ""
                val duration =
                    if (options.duration) options.durationFormatting + duration(effect) else ""
                val icon = if (options.icon) effect.icon else null
                if (name.isEmpty() && duration.isEmpty() && icon == null) return@mapNotNull null
                val nw = measure(name)
                val dw = measure(duration)
                val both = name.isNotEmpty() && duration.isNotEmpty()
                val textWidth =
                    if (options.mode == 1) nw + dw + (if (both) measure(" ") else 0.0)
                    else maxOf(nw, dw)
                val textHeight =
                    when {
                        name.isEmpty() && duration.isEmpty() -> 0.0
                        options.mode == 1 || !both -> fontHeight
                        else -> fontHeight * 2 + lineGap
                    }
                val gap = if (icon != null && textHeight > 0) options.iconSpacing else 0.0
                val width =
                    if (options.mode == 2) maxOf(if (icon != null) 18.0 else 0.0, textWidth)
                    else (if (icon != null) 18.0 else 0.0) + gap + textWidth
                val height =
                    if (options.mode == 2) (if (icon != null) 18.0 else 0.0) + gap + textHeight
                    else maxOf(if (icon != null) 18.0 else 0.0, textHeight)
                Cell(effect, name, duration, icon, width, height)
            }
        if (cells.isEmpty()) return Layout(emptyList(), 0.0, 0.0)
        val maxWidth = cells.maxOf { it.width }
        val maxHeight = cells.maxOf { it.height }
        val rows = ArrayList<Row>()
        var offset = 0.0
        fun aligned(available: Double, size: Double) =
            when (options.alignment) {
                1 -> (available - size) / 2
                2 -> available - size
                else -> 0.0
            }
        for (cell in cells) {
            val x = 2.0 + if (options.horizontal) offset else aligned(maxWidth, cell.width)
            val y = 2.0 + if (options.horizontal) (maxHeight - cell.height) / 2 else offset
            val hasText = cell.name.isNotEmpty() || cell.duration.isNotEmpty()
            val gap = if (cell.icon != null && hasText) options.iconSpacing else 0.0
            val stacked = options.mode == 2
            val tx = x + if (stacked || cell.icon == null) 0.0 else 18.0 + gap
            val ty = y + if (stacked && cell.icon != null) 18.0 + gap else 0.0
            val textWidth = if (stacked) cell.width else cell.width - (tx - x)
            val nameX = tx + if (options.mode == 1) 0.0 else aligned(textWidth, measure(cell.name))
            val durationX =
                if (options.mode == 1 && cell.name.isNotEmpty())
                    tx + measure(cell.name) + measure(" ")
                else tx + aligned(textWidth, measure(cell.duration))
            val durationY =
                ty + if (options.mode != 1 && cell.name.isNotEmpty()) fontHeight + lineGap else 0.0
            rows +=
                Row(
                    cell.effect,
                    cell.name.takeIf { it.isNotEmpty() }?.let { Part(nameX, ty, it) },
                    cell.duration
                        .takeIf { it.isNotEmpty() }
                        ?.let { Part(durationX, durationY, it) },
                    cell.icon?.let {
                        Part(x + if (stacked) aligned(cell.width, 18.0) else 0.0, y, icon = it)
                    },
                )
            offset += (if (options.horizontal) cell.width else cell.height) + options.spacing
        }
        // Keep Artemis's original two-pixel origin and five-pixel right / three-pixel bottom
        // padding.
        return Layout(
            rows,
            7.0 + if (options.horizontal) offset - options.spacing else maxWidth,
            5.0 + if (options.horizontal) maxHeight else offset - options.spacing,
        )
    }
}
