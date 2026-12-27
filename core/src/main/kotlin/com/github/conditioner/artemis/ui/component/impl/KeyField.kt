package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.KeyPressed
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.component.ValueComponent
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

class KeyField(var value: KeyMapping) : ValueComponent<KeyMapping, ComponentStyles>() {
	private var listening = false

	init {
		focusable = true
		style {
			backgroundColor = colorScheme.control
			borderRadius = Theme.CONTROL_RADIUS
		}
		on<Pressed> {
			it.consume()
			listening = true
		}
		on<KeyPressed> { if (listening) capture(it) else startListening(it) }
	}

	override fun intrinsicSize(renderer: GuiRenderer) = Size(90.0, 20.0)

	override fun render(renderer: GuiRenderer) {
		if (!focused) listening = false
		surface(renderer, colorScheme.control, if (focused) colorScheme.accent else colorScheme.border)
		val caption = if (listening) "Press a key" else value.displayName.removePrefix("KEY_")
		text(
			renderer,
			caption,
			(measuredWidth - renderer.stringWidth(caption)) / 2,
			(measuredHeight - renderer.fontHeight) / 2,
			if (listening) colorScheme.muted else colorScheme.text,
		)
	}

	private fun startListening(event: KeyPressed) {
		if (event.key != KeyMapping.KEY_ENTER && event.key != KeyMapping.KEY_SPACE) return
		event.consume()
		listening = !event.repeated
	}

	private fun capture(event: KeyPressed) {
		event.consume()
		val key = event.key ?: return
		if (event.repeated) return
		listening = false
		if (key == KeyMapping.KEY_ESCAPE || key == value) return
		value = key
		changed(key)
	}
}
