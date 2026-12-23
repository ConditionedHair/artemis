package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

open class RectangleElement(
	x: Double,
	y: Double,
	protected val localWidth: Double,
	protected val localHeight: Double,
	color: Color,
) : DrawableElement(x, y, 1.0, 1.0, color) {
	override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
		ScreenController.renderer.drawRectangle(
			left,
			top,
			localWidth * xScale,
			localHeight * yScale,
			color,
		)
	}

	override val width: Double
		get() = localWidth * xScale

	override val height: Double
		get() = localHeight * yScale
}
