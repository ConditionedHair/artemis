package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles

class CustomWidget : Component<ComponentStyles>() {
	private var draw: Canvas.() -> Unit = {}

	fun onRender(draw: Canvas.() -> Unit) {
		this.draw = draw
	}

	override fun render(renderer: GuiRenderer) {
		super.render(renderer)
		Canvas(renderer, left, top, worldScale).draw()
	}
}
