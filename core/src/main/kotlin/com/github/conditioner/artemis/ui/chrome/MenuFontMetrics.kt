package com.github.conditioner.artemis.ui.chrome

import java.awt.Color
import kotlin.math.ceil

/** Pure metrics stay stable even before the game-thread texture upload. */
object MenuFontMetrics {
	const val SCALE = 10.0 / 52.0
	private val widths =
		checkNotNull(javaClass.getResourceAsStream("/startup-font-widths.txt"))
			.bufferedReader(Charsets.US_ASCII)
			.use { it.readText().trim().split(Regex("\\s+")).map(String::toInt).toIntArray() }
			.also { check(it.size == 95 && it.all { width -> width in 0..60 }) }

	/** Native localised captions fall back as a whole, keeping matching draw/measure metrics. */
	fun supports(text: String): Boolean {
		var position = 0
		while (position < text.length) {
			val character = text[position++]
			if (character == '\u00a7' && position < text.length) {
				position++
				continue
			}
			if (character !in ' '..'~') return false
		}
		return true
	}

	fun advance(index: Int): Double = widths[index] * SCALE

	/** Never sample the unused part of a cell, which may contain neighbouring marks. */
	fun cellWidth(index: Int): Int = widths[index] + 4

	fun width(text: String): Int {
		var width = 0.0
		glyphs(text) { index, _ -> width += advance(index) }
		return ceil(width).toInt()
	}

	/** Vanilla colour/reset codes survive; decorative styles have no atlas variants. */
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
