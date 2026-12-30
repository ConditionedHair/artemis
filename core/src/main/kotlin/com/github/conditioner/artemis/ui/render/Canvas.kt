package com.github.conditioner.artemis.ui.render

import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.util.ImageResources
import java.awt.Color

class Canvas(
	private val renderer: GuiRenderer,
	private val left: Double,
	private val top: Double,
	private val scale: Double = 1.0,
) {
	fun at(x: Double, y: Double, draw: Canvas.() -> Unit) = Canvas(renderer, left + x * scale, top + y * scale, scale).draw()

	fun rectangle(x: Double, y: Double, width: Double, height: Double, color: Color, radius: Double = 0.0) {
		if (radius <= 0.0) renderer.drawRectangle(left + x * scale, top + y * scale, width * scale, height * scale, color)
		else renderer.drawRoundedRectangle(left + x * scale, top + y * scale, width * scale, height * scale, radius * scale, color)
	}

	fun outline(x: Double, y: Double, width: Double, height: Double, thickness: Double, color: Color) {
		rectangle(x, y, width, thickness, color)
		rectangle(x, y + height - thickness, width, thickness, color)
		rectangle(x, y, thickness, height, color)
		rectangle(x + width - thickness, y, thickness, height, color)
	}

	fun roundedOutline(x: Double, y: Double, width: Double, height: Double, radius: Double, thickness: Double, color: Color) {
		rectangle(x + radius, y, width - radius * 2, thickness, color)
		rectangle(x + radius, y + height, width - radius * 2, thickness, color)
		rectangle(x, y + radius, thickness, height - radius * 2, color)
		rectangle(x + width, y + radius, thickness, height - radius * 2, color)
		corner(x + radius, y + radius + CORNER_DROP, radius, 0, thickness, color)
		corner(x + width - radius, y + radius + CORNER_DROP, radius, 270, thickness, color)
		corner(x + radius, y + height - radius, radius, 90, thickness, color)
		corner(x + width - radius, y + height - radius, radius, 180, thickness, color)
	}

	private fun corner(x: Double, y: Double, radius: Double, start: Int, thickness: Double, color: Color) =
		renderer.drawHollowArc(
			left + x * scale,
			top + y * scale,
			radius * scale,
			start,
			start + 90,
			thickness * CORNER_WEIGHT * scale,
			color,
		)

	fun text(text: String, x: Double, y: Double, color: Color, size: Double = 1.0): Double {
		renderer.drawString(text, left + x * scale, top + y * scale, size * scale, size * scale, color)
		return x + textWidth(text, size)
	}

	fun text(text: String, x: Double, y: Double, style: ColorStyle): Double {
		if (!style.chroma.value) return text(text, x, y, style.resolve())
		var offset = 0.0
		for (glyph in formattedGlyphs(text)) {
			text(glyph, x + offset, y, style.resolve(left + x * scale + offset, top + y * scale))
			offset += renderer.stringWidth(glyph)
		}
		return x + textWidth(text)
	}

	fun textWidth(text: String, size: Double = 1.0): Double = renderer.stringWidth(text) * size

	val textHeight: Double
		get() = renderer.fontHeight.toDouble()

	fun image(
		image: Any?,
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		u: Double = 0.0,
		v: Double = 0.0,
		regionWidth: Double = 1.0,
		regionHeight: Double = 1.0,
		textureWidth: Double = 1.0,
		textureHeight: Double = 1.0,
	) = renderer.drawImage(
		if (image is String) ImageResources.texture(image, regionWidth / (width * scale)) else image,
		left + x * scale,
		top + y * scale,
		width * scale,
		height * scale,
		u,
		v,
		regionWidth,
		regionHeight,
		textureWidth,
		textureHeight,
	)

	fun glyph(shape: GlyphShape, x: Double, y: Double, size: Double, color: Color) =
		Glyphs.draw(renderer, shape, left + x * scale, top + y * scale, size * scale, color)

	fun item(item: Any?, x: Double, y: Double, decorations: Boolean = false, count: String? = null) =
		renderer.drawItem(item, left + x * scale, top + y * scale, scale, scale, decorations, count)

	fun hotbar(x: Double, y: Double, slots: Int, vertical: Boolean) =
		renderer.drawHotbar(left + x * scale, top + y * scale, slots, vertical, scale, scale)

	fun discs(discs: List<GuiRenderer.Disc>) =
		renderer.drawDiscs(discs.map { it.copy(x = left + it.x * scale, y = top + it.y * scale, radius = it.radius * scale) })

	private companion object {
		const val CORNER_DROP = 0.15
		const val CORNER_WEIGHT = 0.8

		fun formattedGlyphs(text: String): List<String> =
			buildList {
				var formatting = ""
				var index = 0
				while (index < text.length) {
					if (text[index] == '§' && index + 1 < text.length) {
						val code = text[index + 1].lowercaseChar()
						if (code in "0123456789abcdefr") formatting = "" else if (code in "klmno") formatting += "§$code"
						index += 2
						continue
					}
					add(formatting + text[index++])
				}
			}
	}
}
