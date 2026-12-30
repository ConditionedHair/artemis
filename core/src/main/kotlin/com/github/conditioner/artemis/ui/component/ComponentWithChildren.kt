package com.github.conditioner.artemis.ui.component

import com.github.conditioner.artemis.ui.layout.DefaultLayout
import com.github.conditioner.artemis.ui.layout.Layout
import com.github.conditioner.artemis.ui.layout.LayoutProperties
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles
import java.util.concurrent.CopyOnWriteArrayList

abstract class ComponentWithChildren<S : ComponentStyles> : Component<S>() {
	val children: List<Component<*>>
		field = CopyOnWriteArrayList<Component<*>>()

	var layout: Layout = DefaultLayout()

	open val clipsChildren = false

	fun layout(block: LayoutProperties.() -> Unit) = layout.properties.block()

	private fun requireIdle() = check(screen?.rendering != true) { "Cannot change the tree while rendering" }

	fun <C : Component<*>> child(child: C): C {
		requireIdle()
		require(child.parent == null) { "Component already has a parent" }
		require(generateSequence<Component<*>>(this) { it.parent }.none { it === child }) { "Component cycle" }
		children.add(child)
		child.parent = this
		return child
	}

	fun children(vararg children: Component<*>) = children.forEach { child(it) }

	fun children(children: Iterable<Component<*>>) = children.forEach { child(it) }

	fun removeChild(child: Component<*>): Boolean {
		requireIdle()
		val owner = screen
		if (!children.remove(child)) return false
		child.parent = null
		owner?.input?.validate()
		return true
	}

	open fun renderAbove(renderer: GuiRenderer) {}

	override fun intrinsicSize(renderer: GuiRenderer): Size = layout.measure(this)

	override fun measure(renderer: GuiRenderer) {
		children.forEach { if (it.visible) it.measure(renderer) }
		super.measure(renderer)
	}

	override fun arrange() = layout.position(this)
}
