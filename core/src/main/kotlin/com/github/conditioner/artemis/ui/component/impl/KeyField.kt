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
		style { fontSize = Theme.BODY_SIZE }
		on<Pressed> {
			it.consume()
			listening = true
		}
		on<KeyPressed> { if (listening) capture(it) else startListening(it) }
	}

	private fun caption() = if (listening) "Press a key" else value.displayName.removePrefix("KEY_")

	override fun intrinsicSize(renderer: GuiRenderer) =
		Size(maxOf(60.0, renderer.stringWidth(caption()) * styles.fontSize + 16.0), Theme.CONTROL_HEIGHT)

	override fun render(renderer: GuiRenderer) {
		if (!focused) listening = false
		focusRing(renderer, 0.0, 0.0, measuredWidth, measuredHeight, Theme.CONTROL_RADIUS)
		val edge = if (listening || hovered) colorScheme.white else colorScheme.lineStrong
		outline(renderer, 0.0, 0.0, measuredWidth, measuredHeight, Theme.CONTROL_RADIUS, edge)
		val size = styles.fontSize
		text(
			renderer,
			caption(),
			(measuredWidth - renderer.stringWidth(caption()) * size) / 2,
			textTop(renderer, size),
			if (listening) colorScheme.muted else colorScheme.white,
			size,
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
