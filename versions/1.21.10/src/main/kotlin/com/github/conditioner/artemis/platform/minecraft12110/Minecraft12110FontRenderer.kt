package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.Color

internal class Minecraft12110FontRenderer(private val renderer: GuiRenderer) : FontRenderer {
	override val fontHeight: Int
		get() = renderer.fontHeight

	override fun stringWidth(text: String): Double = renderer.stringWidth(text)

	override fun drawString(
		text: String,
		x: Double,
		y: Double,
		scaleX: Double,
		scaleY: Double,
		color: Color,
	) = renderer.drawString(text, x, y, scaleX, scaleY, color)
}
