package com.github.conditioner.artemis.ui.render

import java.awt.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun GuiRenderer.drawOutline(
	x: Double,
	y: Double,
	width: Double,
	height: Double,
	radius: Double,
	thickness: Double,
	color: Color,
) {
	if (color.alpha == 0 || width <= 0.0 || height <= 0.0) return
	val corner = radius.coerceIn(0.0, minOf(width, height) / 2)
	val across = width - corner * 2
	val down = height - corner * 2
	if (across > 0.0) {
		drawRectangle(x + corner, y, across, thickness, color)
		drawRectangle(x + corner, y + height - thickness, across, thickness, color)
	}
	if (down > 0.0) {
		drawRectangle(x, y + corner, thickness, down, color)
		drawRectangle(x + width - thickness, y + corner, thickness, down, color)
	}
	if (corner <= 0.0) return
	val reach = corner - thickness / 2
	for ((quarter, centre) in listOf(
		x + width - corner to y + height - corner,
		x + corner to y + height - corner,
		x + corner to y + corner,
		x + width - corner to y + corner,
	).withIndex()) {
		val points = (0..CORNER_STEPS).map {
			val angle = (quarter + it.toDouble() / CORNER_STEPS) * PI / 2
			centre.first + cos(angle) * reach to centre.second + sin(angle) * reach
		}
		for ((from, to) in points.zipWithNext()) drawLine(from.first, from.second, to.first, to.second, thickness, color)
	}
}

private const val CORNER_STEPS = 6
