package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** Outline sector whose radius and thickness follow horizontal scale. */
open class HollowArcElement(
	name: String,
	x: Double,
	y: Double,
	private val radius: Double,
	private val startAngle: Int,
	private val endAngle: Int,
	private val thickness: Double,
	color: Color,
) : DrawableElement(name, x, y, 1.0, 1.0, color) {
	override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
		val scaledRadius = radius * xScale
		ScreenController.renderer.drawHollowArc(
			left + scaledRadius,
			top + scaledRadius,
			scaledRadius,
			startAngle,
			endAngle,
			thickness * xScale,
			color,
		)
	}

	override val width: Double
		get() = radius * 2.0

	override val height: Double
		get() = radius * 2.0
}
