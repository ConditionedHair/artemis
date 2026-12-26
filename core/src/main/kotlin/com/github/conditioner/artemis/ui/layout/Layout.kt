package com.github.conditioner.artemis.ui.layout

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.Size

abstract class Layout {
	val properties = LayoutProperties()

	abstract fun measure(component: ComponentWithChildren<*>): Size

	protected abstract fun positionFlow(component: ComponentWithChildren<*>, children: List<Component<*>>)

	fun position(component: ComponentWithChildren<*>) {
		positionFlow(component, flow(component))
		component.children.forEach {
			if (it.visible && it.absolute) place(it, 0.0, 0.0, component.measuredWidth, component.measuredHeight)
		}
	}

	protected fun flow(component: ComponentWithChildren<*>): List<Component<*>> =
		component.children.filter { it.visible && !it.absolute }

	protected fun fillsWidth(child: Component<*>) =
		child.fillWidth || properties.childWidth == ChildSize.FILL

	protected fun fillsHeight(child: Component<*>) =
		child.fillHeight || properties.childHeight == ChildSize.FILL

	protected fun place(child: Component<*>, x: Double, y: Double, width: Double, height: Double) {
		child.layoutX = x
		child.layoutY = y
		if (fillsWidth(child)) child.measuredWidth = maxOf(0.0, width) / child.scale
		if (fillsHeight(child)) child.measuredHeight = maxOf(0.0, height) / child.scale
		child.arrange()
	}

	protected fun gaps(gap: Double, count: Int) = gap * maxOf(0, count - 1)
}
