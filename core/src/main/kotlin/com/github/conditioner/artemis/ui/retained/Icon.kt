package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.UiIcon

class Icon(val icon: UiIcon) : Element() {
	override fun intrinsicSize(renderer: GuiRenderer) = 18.0 to 18.0

	override fun draw(renderer: GuiRenderer) {
		super.draw(renderer)
		icon.draw(renderer, left, top, right - left, bottom - top)
	}
}
