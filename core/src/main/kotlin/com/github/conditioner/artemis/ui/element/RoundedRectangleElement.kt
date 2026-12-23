package com.github.conditioner.artemis.ui.element

import java.awt.Color

class RoundedRectangleElement(
	x: Double,
	y: Double,
	width: Double,
	height: Double,
	radius: Double,
	color: Color,
) :
	ElementGroup(
			x,
			y,
			1.0,
			1.0,
			color,
			ArcElement(0.0, 0.0, radius, 0, 90, Color.WHITE),
			ArcElement(width - radius * 2.0, 0.0, radius, 270, 360, Color.WHITE),
			ArcElement(0.0, height - radius * 2.0, radius, 90, 180, Color.WHITE),
			ArcElement(
				width - radius * 2.0,
				height - radius * 2.0,
				radius,
				180,
				270,
				Color.WHITE,
			),
			RectangleElement(0.0, radius, width, height - radius * 2.0, Color.WHITE),
			RectangleElement(radius, 0.0, width - radius * 2.0, radius, Color.WHITE),
			RectangleElement(
				radius,
				height - radius,
				width - radius * 2.0,
				radius,
				Color.WHITE,
			),
		)
