package com.github.conditioner.artemis.ui.element

import java.awt.Color

class HollowRectangleElement(
	x: Double,
	y: Double,
	width: Double,
	height: Double,
	thickness: Double,
	color: Color,
) : ElementGroup(x, y, 1.0, 1.0, color) {
	init {
		addChildren(
			RectangleElement(0.0, 0.0, width, thickness, Color.WHITE),
			RectangleElement(0.0, height - thickness, width, thickness, Color.WHITE),
			RectangleElement(
				0.0,
				thickness,
				thickness,
				height - thickness * 2.0,
				Color.WHITE,
			),
			RectangleElement(
				width - thickness,
				thickness,
				thickness,
				height - thickness * 2.0,
				Color.WHITE,
			),
		)
	}
}
