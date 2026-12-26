package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.style.ComponentStyles

class Icon(private val icon: UiIcon) : Component<ComponentStyles>() {
	override fun intrinsicSize(renderer: GuiRenderer) = Size(18.0, 18.0)

	override fun render(renderer: GuiRenderer) {
		super.render(renderer)
		icon.draw(renderer, left, top, right - left, bottom - top)
	}
}
