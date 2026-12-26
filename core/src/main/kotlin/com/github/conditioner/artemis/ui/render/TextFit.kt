package com.github.conditioner.artemis.ui.render

internal fun GuiRenderer.fitText(text: String, width: Double): String {
	if (stringWidth(text) <= width) return text
	if (stringWidth("...") > width) return ""
	return text.take(fitLength(text, width - stringWidth("..."))) + "..."
}

internal fun GuiRenderer.fitLength(text: String, width: Double): Int {
	var fits = 0
	var tooLong = text.length + 1
	while (tooLong - fits > 1) {
		val middle = (fits + tooLong) / 2
		if (stringWidth(text.take(middle)) <= width) fits = middle else tooLong = middle
	}
	return fits
}
