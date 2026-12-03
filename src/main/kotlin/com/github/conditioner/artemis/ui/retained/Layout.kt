package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.ui.render.GuiRenderer

class Box : Container()

class Column : Container() {
    override fun intrinsicSize(renderer: GuiRenderer): Pair<Double, Double> {
        val items = children.filter { it.visible && !it.absolute }
        return (items.maxOfOrNull { it.measuredWidth * it.scaleX } ?: 0.0) + padding * 2 to
            items.sumOf { it.measuredHeight * it.scaleY } +
                gap * maxOf(0, items.size - 1) +
                padding * 2
    }

    internal override fun arrange() {
        val items = children.filter { it.visible && !it.absolute }
        val flexible = items.count { it.fillHeight }
        val remaining =
            measuredHeight -
                padding * 2 -
                gap * maxOf(0, items.size - 1) -
                items.filterNot { it.fillHeight }.sumOf { it.measuredHeight * it.scaleY }
        var offset = padding
        children
            .filter { it.visible }
            .forEach {
                val slot =
                    if (!it.absolute && it.fillHeight && flexible > 0)
                        maxOf(0.0, remaining / flexible)
                    else it.measuredHeight * it.scaleY
                place(it, padding, offset, measuredWidth - padding * 2, slot)
                if (!it.absolute) offset += it.measuredHeight * it.scaleY + gap
            }
    }
}

class Row : Container() {
    override fun intrinsicSize(renderer: GuiRenderer): Pair<Double, Double> {
        val items = children.filter { it.visible && !it.absolute }
        return items.sumOf { it.measuredWidth * it.scaleX } +
            gap * maxOf(0, items.size - 1) +
            padding * 2 to
            (items.maxOfOrNull { it.measuredHeight * it.scaleY } ?: 0.0) + padding * 2
    }

    internal override fun arrange() {
        val items = children.filter { it.visible && !it.absolute }
        val flexible = items.count { it.fillWidth }
        val remaining =
            measuredWidth -
                padding * 2 -
                gap * maxOf(0, items.size - 1) -
                items.filterNot { it.fillWidth }.sumOf { it.measuredWidth * it.scaleX }
        var offset = padding
        children
            .filter { it.visible }
            .forEach {
                val slot =
                    if (it.fillWidth && flexible > 0) maxOf(0.0, remaining / flexible)
                    else it.measuredWidth * it.scaleX
                val rowHeight = maxOf(0.0, measuredHeight - padding * 2)
                val childY =
                    if (it.fillHeight) padding
                    else padding + maxOf(0.0, rowHeight - it.measuredHeight * it.scaleY) / 2.0
                place(it, offset, childY, slot, rowHeight)
                if (!it.absolute) offset += it.measuredWidth * it.scaleX + gap
            }
    }
}

class Grid(val columns: Int = 2) : Container() {
    init {
        require(columns > 0)
    }

    private fun rows() = children.filter { it.visible && !it.absolute }.chunked(columns)

    override fun intrinsicSize(renderer: GuiRenderer): Pair<Double, Double> {
        val rows = rows()
        val cellWidth = rows.flatten().maxOfOrNull { it.measuredWidth * it.scaleX } ?: 0.0
        return cellWidth * columns + gap * (columns - 1) + padding * 2 to
            rows.sumOf { row -> row.maxOf { it.measuredHeight * it.scaleY } } +
                gap * maxOf(0, rows.size - 1) +
                padding * 2
    }

    internal override fun arrange() {
        val slot = maxOf(0.0, (measuredWidth - padding * 2 - gap * (columns - 1)) / columns)
        var offset = padding
        rows().forEach { row ->
            val rowHeight = row.maxOf { it.measuredHeight * it.scaleY }
            row.forEachIndexed { index, child ->
                place(child, padding + index * (slot + gap), offset, slot, rowHeight)
            }
            offset += rowHeight + gap
        }
        children
            .filter { it.visible && it.absolute }
            .forEach { place(it, 0.0, 0.0, measuredWidth, measuredHeight) }
    }
}

/** A clipped vertical viewport. Put a Column inside for flowing content. */
class Scroll : Container() {
    var offset = 0.0
    var scrollStep = 24.0
    var contentHeight = 0.0
        private set

    override val clipsChildren = true

    internal override fun arrange() {
        contentHeight =
            (children.filter { it.visible }.maxOfOrNull { it.y + it.measuredHeight * it.scaleY }
                ?: 0.0) + padding * 2
        offset = offset.coerceIn(0.0, maxOf(0.0, contentHeight - measuredHeight))
        children
            .filter { it.visible }
            .forEach {
                place(
                    it,
                    padding,
                    padding - offset,
                    measuredWidth - padding * 2,
                    it.measuredHeight * it.scaleY,
                )
            }
    }

    override fun draw(renderer: GuiRenderer) {
        super.draw(renderer)
        if (contentHeight <= measuredHeight) return
        val thumbHeight = maxOf(12.0, measuredHeight * measuredHeight / contentHeight)
        val thumbY = (measuredHeight - thumbHeight) * offset / (contentHeight - measuredHeight)
        rectangle(renderer, measuredWidth + 3.0, 0.0, 2.0, measuredHeight, Theme.surface)
        rectangle(renderer, measuredWidth + 3.0, thumbY, 2.0, thumbHeight, Theme.muted)
    }

    internal fun reveal(element: Element) {
        val delta =
            when {
                element.top < top -> (element.top - top) / worldScaleY
                element.bottom > bottom -> (element.bottom - bottom) / worldScaleY
                else -> 0.0
            }
        if (delta != 0.0) {
            offset += delta
            arrange()
        }
    }

    override fun scroll(delta: Double): Boolean {
        val previous = offset
        offset =
            (offset - delta * scrollStep).coerceIn(0.0, maxOf(0.0, contentHeight - measuredHeight))
        arrange()
        return offset != previous
    }
}
