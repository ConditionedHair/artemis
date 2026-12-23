package com.github.conditioner.artemis.ui.element

import java.awt.Color

class HollowRoundedRectangleElement(
	x: Double,
	y: Double,
	width: Double,
	height: Double,
	radius: Double,
	thickness: Double,
	color: Color,
) :
	ElementGroup(
			x,
			y,
			1.0,
			1.0,
			color,
			RectangleElement(radius, 0.0, width - radius * 2.0, thickness, Color.WHITE),
			RectangleElement(radius, height, width - radius * 2.0, thickness, Color.WHITE),
			RectangleElement(0.0, radius, thickness, height - radius * 2.0, Color.WHITE),
			RectangleElement(width, radius, thickness, height - radius * 2.0, Color.WHITE),
			HollowArcElement(0.0, 0.15, radius, 0, 90, thickness * 0.8, Color.WHITE),
			HollowArcElement(
				width - radius * 2.0,
				0.15,
				radius,
				270,
				360,
				thickness * 0.8,
				Color.WHITE,
			),
			HollowArcElement(
				0.0,
				height - radius * 2.0,
				radius,
				90,
				180,
				thickness * 0.8,
				Color.WHITE,
			),
			HollowArcElement(
				width - radius * 2.0,
				height - radius * 2.0,
				radius,
				180,
				270,
				thickness * 0.8,
				Color.WHITE,
			),
		)
