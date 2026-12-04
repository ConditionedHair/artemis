package com.github.conditioner.artemis.mod.impl.resourcepack

/** Word wrapping preserves Minecraft formatting, paragraphs and indivisible Unicode/code tokens. */
internal fun wrapPackDescription(text: String, maxWidth: Double, measure: (String) -> Double): List<String> {
	require(maxWidth > 0)
	val lines = mutableListOf<String>()
	var formatting = ""
	for (paragraph in text.replace("\r\n", "\n").split('\n')) {
		var line = formatting
		var hasContent = false
		fun flush() {
			lines.add(line)
			formatting = activePackFormatting(line)
			line = formatting
			hasContent = false
		}
		for (word in paragraph.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
			val candidate = line + (if (hasContent) " " else "") + word
			if (measure(candidate) <= maxWidth) {
				line = candidate
				hasContent = true
				continue
			}
			if (hasContent) flush()
			var index = 0
			while (index < word.length) {
				val code = word[index] == '§' && index + 1 < word.length
				val count = when {
					code -> 2
					Character.isHighSurrogate(word[index]) && index + 1 < word.length && Character.isLowSurrogate(word[index + 1]) -> 2
					else -> 1
				}
				val token = word.substring(index, index + count)
				if (hasContent && !code && measure(line + token) > maxWidth) flush()
				line += token
				if (!code) hasContent = true
				index += count
			}
		}
		flush()
	}
	return lines
}

/** Colours reset style flags, and reset restores the HUD's configured base colour. */
private fun activePackFormatting(text: String): String {
	var color = ""
	val styles = linkedSetOf<Char>()
	var index = 0
	while (index + 1 < text.length) {
		if (text[index++] != '§') continue
		val code = text[index++].lowercaseChar()
		when (code) {
			in "0123456789abcdef" -> { color = "§$code"; styles.clear() }
			'r' -> { color = ""; styles.clear() }
			in "klmno" -> styles.add(code)
		}
	}
	return color + styles.joinToString("") { "§$it" }
}
