package com.github.conditioner.artemis.ui.layout

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.Size

class GridLayout(private val columns: Int) : Layout() {
	init {
		require(columns > 0)
	}

	override fun measure(component: ComponentWithChildren<*>): Size {
		val children = flow(component)
		val rows = children.chunked(columns)
		val padding = component.styles.padding
		return Size(
			(children.maxOfOrNull { it.outerWidth } ?: 0.0) * columns + gaps(properties.gap.x, columns) + padding.horizontal,
			rows.sumOf(::rowHeight) + gaps(properties.gap.y, rows.size) + padding.vertical,
		)
	}

	override fun positionFlow(component: ComponentWithChildren<*>, children: List<Component<*>>) {
		val padding = component.styles.padding
		val gap = properties.gap
		val cell = maxOf(0.0, (component.measuredWidth - padding.horizontal - gaps(gap.x, columns)) / columns)
		var y = padding.top
		for (row in children.chunked(columns)) {
			val height = rowHeight(row)
			row.forEachIndexed { column, child -> place(child, padding.left + column * (cell + gap.x), y, cell, height) }
			y += height + gap.y
		}
	}

	private fun rowHeight(row: List<Component<*>>) = row.maxOf { it.outerHeight }
}
