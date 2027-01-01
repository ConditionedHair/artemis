package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.KeyPressed
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.component.ValueComponent
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.motion.TextChange
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.faded
import kotlin.math.PI
import kotlin.math.cos

class KeyField(var value: KeyMapping) : ValueComponent<KeyMapping, ComponentStyles>() {
	private val edge = Animated(0.0, MotionToken.TOUCH, essential = true)
	private val shownCaption = TextChange()
	private var listeningNanos = 0L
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
		if (!listening) listeningNanos = Motion.now()
		edge.animateTo(if (listening || hovered) 1.0 else 0.0)
		val line = Motion.mix(colorScheme.lineStrong, colorScheme.white, edge.value * pulse())
		outline(renderer, 0.0, 0.0, measuredWidth, measuredHeight, Theme.CONTROL_RADIUS, line)
		shownCaption.show(caption())
		val size = styles.fontSize
		text(
			renderer,
			caption(),
			(measuredWidth - renderer.stringWidth(caption()) * size) / 2,
			textTop(renderer, size) + shownCaption.rise,
			(if (listening) colorScheme.muted else colorScheme.white).faded(shownCaption.opacity),
			size,
		)
	}

	private fun pulse(): Double {
		if (!listening || Motion.reduced) return 1.0
		val turns = (Motion.now() - listeningNanos) / 1_000_000.0 / PULSE_MILLIS
		return 1 - PULSE_DEPTH * (1 - cos(turns * 2 * PI)) / 2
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

	private companion object {
		const val PULSE_MILLIS = 1400.0
		const val PULSE_DEPTH = 0.7
	}
}
