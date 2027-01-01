package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.component.ChangeListeners
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.motion.TextChange
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.faded

class Choice<T>(
	private val options: List<T>,
	var value: T,
	private val label: (T) -> String = { it.toString() },
) : Button() {
	private val shownLabel = TextChange()
	private val changes = ChangeListeners<T>()

	init {
		on<Clicked> { if (options.isNotEmpty()) choose(options[(options.indexOf(value) + 1) % options.size]) }
	}

	fun onChange(listener: (T) -> Unit) = changes.add(listener)

	private fun choose(next: T) {
		if (next == value) return
		value = next
		changes.notify(next)
	}

	override fun intrinsicSize(renderer: GuiRenderer): Size {
		val widest = options.maxOfOrNull { renderer.stringWidth(label(it)) } ?: 0.0
		return Size(widest * styles.fontSize + PADDING * 2 + ARROW_SPACE, Theme.CONTROL_HEIGHT)
	}

	override fun render(renderer: GuiRenderer) {
		frame(renderer)
		val size = styles.fontSize
		val caption = renderer.fitText(label(value), (measuredWidth - PADDING * 2 - ARROW_SPACE) / size + ROUNDING)
		shownLabel.show(caption)
		val ink = (if (effectiveEnabled) colorScheme.white else colorScheme.muted).faded(shownLabel.opacity)
		text(renderer, caption, PADDING, textTop(renderer, size) + shownLabel.rise, ink, size)
		glyph(renderer, GlyphShape.NEXT, measuredWidth - PADDING - ARROW, ARROW, colorScheme.silver)
	}

	private companion object {
		const val PADDING = 7.0
		const val ARROW = 9.0
		const val ARROW_SPACE = 13.0
		const val ROUNDING = 1e-6
	}
}
