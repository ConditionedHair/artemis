package com.github.conditioner.artemis.ui.element

import java.awt.Color

open class ElementGroup(
	x: Double,
	y: Double,
	xScale: Double,
	yScale: Double,
	color: Color,
	vararg children: DrawableElement,
) : DrawableElement(x, y, xScale, yScale, color) {
	private val children = mutableListOf<DrawableElement>()

	init {
		addChildren(*children)
	}

	fun addChildren(vararg children: DrawableElement) {
		children.forEach(::addChild)
	}

	open fun addChild(child: DrawableElement) {
		children.add(child)
		if (isAttached && !child.isAttached) child.attach(this)
	}

	protected fun clearChildren() = children.clear()

	override val width: Double
		get() = children.fold(0.0) { width, child -> maxOf(child.left + child.width - left, width) }

	override val height: Double
		get() = children.fold(0.0) { height, child -> maxOf(child.top + child.height - top, height) }

	override fun attach(parent: ElementGroup?) {
		super.attach(parent)
		children.forEach { it.attach(this) }
	}

	override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
		children.forEach { it.render() }
	}
}
