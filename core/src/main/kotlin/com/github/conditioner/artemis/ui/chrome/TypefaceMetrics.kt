package com.github.conditioner.artemis.ui.chrome

import java.awt.Color

object TypefaceMetrics {
	const val SCALE = 10.0 / 52.0

	fun supports(text: String, ignoresStyles: Boolean): Boolean {
		var position = 0
		while (position < text.length) {
			val character = text[position++]
			if (character == '\u00a7' && position < text.length) {
				if (!ignoresStyles && text[position].lowercaseChar() in "klmno") return false
				position++
				continue
			}
			if (character !in ' '..'~') return false
		}
		return true
	}

	fun glyphs(text: String, draw: (index: Int, formatting: Int) -> Unit) {
		var formatting = -1
		var position = 0
		while (position < text.length) {
			val character = text[position++]
			if (character == '\u00a7' && position < text.length) {
				val code = text[position++].lowercaseChar()
				val color = "0123456789abcdef".indexOf(code)
				if (color >= 0) formatting = color else if (code == 'r') formatting = -1
				continue
			}
			draw((if (character in ' '..'~') character else '?').code - 32, formatting)
		}
	}

	fun color(formatting: Int, base: Color): Color {
		if (formatting < 0) return base
		val bright = (formatting shr 3 and 1) * 85
		var red = (formatting shr 2 and 1) * 170 + bright
		val green = (formatting shr 1 and 1) * 170 + bright
		val blue = (formatting and 1) * 170 + bright
		if (formatting == 6) red += 85
		return Color(red, green, blue, base.alpha)
	}
}
