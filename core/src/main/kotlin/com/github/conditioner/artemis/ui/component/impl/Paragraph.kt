package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.colorScheme

class Paragraph(private val text: String, private val maxLines: Int) : Component<ComponentStyles>() {
	init {
		style { color = colorScheme.muted }
	}

	private fun lines(renderer: GuiRenderer, width: Double): List<String> {
		val limit = width / styles.fontSize
		val result = mutableListOf<String>()
		var current = ""
		for (word in text.split(' ')) {
			val candidate = if (current.isEmpty()) word else "$current $word"
			if (renderer.stringWidth(candidate) <= limit || current.isEmpty()) {
				current = candidate
			} else {
				result.add(current)
				current = word
			}
		}
		if (current.isNotEmpty()) result.add(current)
		if (result.size > maxLines) {
			val kept = result.take(maxLines).toMutableList()
			kept[maxLines - 1] = renderer.fitText(kept[maxLines - 1] + "...", limit)
			return kept
		}
		return result
	}

	override fun intrinsicSize(renderer: GuiRenderer): Size {
		val width = if (bounds.width > 0) bounds.width else renderer.stringWidth(text) * styles.fontSize
		return Size(width, lines(renderer, width).size.coerceAtLeast(1) * renderer.fontHeight * styles.fontSize * LINE_HEIGHT)
	}

	override fun render(renderer: GuiRenderer) {
		val size = styles.fontSize
		lines(renderer, measuredWidth).forEachIndexed { index, line ->
			text(renderer, line, 0.0, index * renderer.fontHeight * size * LINE_HEIGHT, size = size)
		}
	}

	private companion object {
		const val LINE_HEIGHT = 1.25
	}
}
