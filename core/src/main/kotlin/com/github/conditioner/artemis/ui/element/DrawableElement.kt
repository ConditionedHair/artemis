package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.util.ColorMath
import java.awt.Color

abstract class DrawableElement(
	var localX: Double,
	var localY: Double,
	var localScaleX: Double,
	var localScaleY: Double,
	private val localColor: Color,
) {
	private var parent: ElementGroup? = null
	internal var isAttached: Boolean = false
		private set

	val left: Double
		get() = parent?.let { it.left + localX * it.xScale } ?: localX

	val right: Double
		get() = left + width

	val top: Double
		get() = parent?.let { it.top + localY * it.yScale } ?: localY

	val bottom: Double
		get() = top + height

	val xScale: Double
		get() = parent?.let { it.xScale * localScaleX } ?: localScaleX

	val yScale: Double
		get() = parent?.let { it.yScale * localScaleY } ?: localScaleY

	val color: Color
		get() = parent?.let { ColorMath.multiply(it.color, localColor) } ?: localColor

	abstract val width: Double

	abstract val height: Double

	fun render() = render(left, top, xScale, yScale, color)

	abstract fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color)

	internal open fun attach(parent: ElementGroup?) {
		this.parent = parent
		isAttached = true
	}
}
