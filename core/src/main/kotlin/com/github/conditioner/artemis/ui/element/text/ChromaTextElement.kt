package com.github.conditioner.artemis.ui.element.text

import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

class ChromaTextElement(
	override val text: String,
	x: Double,
	y: Double,
	xScale: Double,
	yScale: Double,
	private val alpha: Int,
	private val cycleTime: Int,
) : ElementGroup(x, y, xScale, yScale, Color.WHITE), TextContent {
	override val width: Double
		get() = ScreenController.renderer.stringWidth(text) * xScale

	override val height: Double
		get() = ScreenController.renderer.fontHeight * yScale

	override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
		clearChildren()
		var offsetX = 0.0
		var formatting = ""
		var index = 0
		while (index < text.length) {
			if (text[index] == '§' && index + 1 < text.length) {
				val code = text[index + 1].lowercaseChar()
				if (code in "0123456789abcdefr") formatting = ""
				else if (code in "klmno") formatting += "§$code"
				index += 2
				continue
			}
			val glyph = formatting + text[index]
			addChild(
				TextElement(
					glyph,
					offsetX,
					0.0,
					1.0,
					1.0,
					HudElements.chroma(this.left + offsetX, this.top, alpha, cycleTime),
				)
			)
			offsetX += ScreenController.renderer.stringWidth(glyph)
			index++
		}
		super.render(left, top, xScale, yScale, color)
	}
}
