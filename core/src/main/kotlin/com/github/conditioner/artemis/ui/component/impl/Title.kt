package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.theme.Theme

class Title(text: String = "") : Label(text) {
	init {
		style { fontSize = Theme.TITLE_SIZE }
	}

	override fun font(renderer: GuiRenderer) = renderer.titleRenderer

	override fun render(renderer: GuiRenderer) {
		val font = font(renderer)
		val fit = minOf(styles.fontSize, measuredWidth / font.stringWidth(text).coerceAtLeast(1.0))
		text(font, text, 0.0, (measuredHeight - font.fontHeight * fit) / 2, size = fit)
	}
}
