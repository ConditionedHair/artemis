package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.style.ComponentStyles

open class Label(var text: String = "") : Component<ComponentStyles>() {
	protected open fun font(renderer: GuiRenderer) = renderer

	override fun intrinsicSize(renderer: GuiRenderer) =
		Size(font(renderer).stringWidth(text) * styles.fontSize, renderer.fontHeight * styles.fontSize)

	override fun render(renderer: GuiRenderer) {
		super.render(renderer)
		val size = styles.fontSize
		val font = font(renderer)
		text(font, font.fitText(text, measuredWidth / size + ROUNDING), 0.0, 0.0, size = size)
	}

	private companion object {
		const val ROUNDING = 1e-6
	}
}
