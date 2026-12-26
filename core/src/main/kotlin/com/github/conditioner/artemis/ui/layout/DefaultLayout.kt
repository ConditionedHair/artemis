package com.github.conditioner.artemis.ui.layout

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.Size

class DefaultLayout : Layout() {
	override fun measure(component: ComponentWithChildren<*>): Size {
		val children = flow(component)
		val padding = component.styles.padding
		val gap = properties.gap
		return if (properties.direction.isHorizontal) {
			Size(
				children.sumOf { it.outerWidth } + gaps(gap.x, children.size) + padding.horizontal,
				(children.maxOfOrNull { it.outerHeight } ?: 0.0) + padding.vertical,
			)
		} else {
			Size(
				(children.maxOfOrNull { it.outerWidth } ?: 0.0) + padding.horizontal,
				children.sumOf { it.outerHeight } + gaps(gap.y, children.size) + padding.vertical,
			)
		}
	}

	override fun positionFlow(component: ComponentWithChildren<*>, children: List<Component<*>>) {
		val ordered = if (properties.direction.isReverse) children.asReversed() else children
		val width = component.measuredWidth - component.styles.padding.horizontal
		val height = component.measuredHeight - component.styles.padding.vertical
		if (properties.direction.isHorizontal) positionRow(component, ordered, width, maxOf(0.0, height))
		else positionColumn(component, ordered, maxOf(0.0, width), height)
	}

	private fun positionRow(
		component: ComponentWithChildren<*>,
		children: List<Component<*>>,
		width: Double,
		height: Double,
	) {
		val padding = component.styles.padding
		val (filling, fixed) = children.partition(::fillsWidth)
		val spare = width - gaps(properties.gap.x, children.size) - fixed.sumOf { it.outerWidth }
		var x = padding.left + if (filling.isEmpty()) lead(spare, properties.align.share) else 0.0
		for (child in children) {
			val slot = if (fillsWidth(child)) maxOf(0.0, spare / filling.size) else child.outerWidth
			val y = if (fillsHeight(child)) 0.0 else lead(height - child.outerHeight, properties.justify.share)
			place(child, x, padding.top + y, slot, height)
			x += child.outerWidth + properties.gap.x
		}
	}

	private fun positionColumn(
		component: ComponentWithChildren<*>,
		children: List<Component<*>>,
		width: Double,
		height: Double,
	) {
		val padding = component.styles.padding
		val (filling, fixed) = children.partition(::fillsHeight)
		val spare = height - gaps(properties.gap.y, children.size) - fixed.sumOf { it.outerHeight }
		var y = padding.top + if (filling.isEmpty()) lead(spare, properties.justify.share) else 0.0
		for (child in children) {
			val slot = if (fillsHeight(child)) maxOf(0.0, spare / filling.size) else child.outerHeight
			val x = if (fillsWidth(child)) 0.0 else lead(width - child.outerWidth, properties.align.share)
			place(child, padding.left + x, y, width, slot)
			y += child.outerHeight + properties.gap.y
		}
	}

	private fun lead(space: Double, share: Double) = maxOf(0.0, space) * share
}
