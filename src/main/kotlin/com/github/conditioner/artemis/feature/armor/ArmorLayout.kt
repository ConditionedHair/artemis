package com.github.conditioner.artemis.feature.armor

/** Measures every label before placing icons, so HUD bounds also enclose long item names. */
internal object ArmorLayout {
    data class Placement(val iconX: Double, val iconY: Double, val textX: Double, val textY: Double)

    data class Result(
        val width: Double,
        val height: Double,
        val slots: List<Placement>,
        val stripX: Double = 0.0,
        val stripY: Double = 0.0,
    )

    fun measure(
        labels: List<Double>,
        textHeight: Double,
        horizontal: Boolean,
        vanilla: Boolean,
        padding: Double,
        position: Int,
    ): Result {
        if (labels.isEmpty()) return Result(0.0, 0.0, emptyList())
        val first = position == 0 || position == 2
        val stacked = position >= 2
        if (vanilla) {
            // Match Evergreen: labels stay outside the unbroken strip. Left/Above select
            // its leading side, Right/Below its trailing side. Long adjacent names may overlap.
            val length = labels.size * 20.0 + 2.0
            val labelled = labels.any { it > 0.0 }
            val gap = if (labelled) 2.0 else 0.0
            val labelHeight = if (labelled) textHeight else 0.0
            val labelWidth = labels.maxOrNull() ?: 0.0
            val before =
                if (horizontal)
                    labels.indices.maxOf {
                        if (labels[it] > 0) maxOf(0.0, labels[it] / 2 - (11 + it * 20)) else 0.0
                    }
                else 0.0
            val after =
                if (horizontal)
                    labels.indices.maxOf {
                        if (labels[it] > 0) maxOf(0.0, 11 + it * 20 + labels[it] / 2 - length)
                        else 0.0
                    }
                else 0.0
            val sx = if (horizontal) before else if (first) labelWidth + gap else 0.0
            val sy = if (horizontal && first) labelHeight + gap else 0.0
            return Result(
                if (horizontal) before + length + after else 22 + gap + labelWidth,
                if (horizontal) 22 + gap + labelHeight else length,
                labels.mapIndexed { i, width ->
                    Placement(
                        sx + if (horizontal) 3 + i * 20.0 else 3.0,
                        sy + if (horizontal) 3.0 else 3 + i * 20.0,
                        if (horizontal) sx + 11 + i * 20 - width / 2
                        else if (first) labelWidth - width else sx + 22 + gap,
                        if (horizontal) {
                            if (first) 0.0 else sy + 22 + gap
                        } else sy + 11 + i * 20 - labelHeight / 2,
                    )
                },
                sx,
                sy,
            )
        }
        val widths = labels.map {
            if (stacked) maxOf(16.0, it) else 16 + if (it > 0) 2 + it else 0.0
        }
        val heights = labels.map {
            if (stacked && it > 0) 18 + textHeight else maxOf(16.0, if (it > 0) textHeight else 0.0)
        }
        val width =
            if (horizontal) widths.sum() + padding * (labels.size - 1) else widths.maxOrNull()!!
        val height =
            if (horizontal) heights.maxOrNull()!! else heights.sum() + padding * (labels.size - 1)
        var cursor = 0.0
        val slots =
            labels.indices.map { i ->
                val w = widths[i]
                val h = heights[i]
                val x =
                    if (horizontal) cursor
                    else if (position == 1) 0.0
                    else if (position == 0) width - w else (width - w) / 2
                val y = if (horizontal) (height - h) / 2 else cursor
                val gap = if (labels[i] > 0) 2.0 else 0.0
                val iconX = x + if (stacked) (w - 16) / 2 else if (first) labels[i] + gap else 0.0
                val iconY =
                    y +
                        if (stacked) {
                            if (first && labels[i] > 0) textHeight + gap else 0.0
                        } else (h - 16) / 2
                val tx = x + if (stacked) (w - labels[i]) / 2 else if (first) 0.0 else 16 + gap
                val ty =
                    y +
                        if (stacked) {
                            if (first) 0.0 else 16 + gap
                        } else (h - textHeight) / 2
                cursor += (if (horizontal) w else h) + padding
                Placement(iconX, iconY, tx, ty)
            }
        return Result(width, height, slots)
    }
}
