package com.github.conditioner.artemis.ui.layout

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.Size

class StackLayout(private val shiftY: () -> Double = { 0.0 }) : Layout() {
	override fun measure(component: ComponentWithChildren<*>): Size {
		val children = flow(component)
		val padding = component.styles.padding
		return Size(
			(children.maxOfOrNull { it.bounds.x + it.outerWidth } ?: 0.0) + padding.horizontal,
			(children.maxOfOrNull { it.bounds.y + it.outerHeight } ?: 0.0) + padding.vertical,
		)
	}

	override fun positionFlow(component: ComponentWithChildren<*>, children: List<Component<*>>) {
		val padding = component.styles.padding
		val width = component.measuredWidth - padding.horizontal
		val height = component.measuredHeight - padding.vertical
		children.forEach { place(it, padding.left, padding.top + shiftY(), width, height) }
	}
}
