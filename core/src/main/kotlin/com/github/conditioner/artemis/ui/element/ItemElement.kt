package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

class ItemElement(
	x: Double,
	y: Double,
	private val itemStack: Any?,
	private val decorations: Boolean = false,
	private val countOverride: String? = null,
) : DrawableElement(x, y, 1.0, 1.0, Color.WHITE) {
	override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
		ScreenController.renderer.drawItem(
			itemStack,
			left,
			top,
			xScale,
			yScale,
			decorations,
			countOverride,
		)
	}

	override val width: Double
		get() = 16.0 * xScale

	override val height: Double
		get() = 16.0 * yScale
}
