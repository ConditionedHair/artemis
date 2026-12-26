package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.style.ComponentStyles

class Label(var text: String = "") : Component<ComponentStyles>() {
	override fun intrinsicSize(renderer: GuiRenderer) =
		Size(renderer.stringWidth(text) * styles.fontSize, renderer.fontHeight * styles.fontSize)

	override fun render(renderer: GuiRenderer) {
		super.render(renderer)
		val size = styles.fontSize
		text(renderer, renderer.fitText(text, measuredWidth / size + ROUNDING), 0.0, 0.0, size = size)
	}

	private companion object {
		const val ROUNDING = 1e-6
	}
}
