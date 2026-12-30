package com.github.conditioner.artemis.ui.render

import java.awt.Color

interface FontRenderer {
	val fontHeight: Int

	fun stringWidth(text: String): Double

	fun drawString(
		text: String,
		x: Double,
		y: Double,
		scaleX: Double,
		scaleY: Double,
		color: Color,
	)
}
