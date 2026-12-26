package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.Dragged
import com.github.conditioner.artemis.ui.callback.KeyPressed
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.component.ValueComponent
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.util.Locale

class Slider(
	value: Double = 0.0,
	private val range: ClosedFloatingPointRange<Double> = 0.0..1.0,
) : ValueComponent<Double, ComponentStyles>() {
	var value = value.coerceIn(range.start, range.endInclusive)
		set(value) {
			field = value.coerceIn(range.start, range.endInclusive)
		}

	init {
		require(
			range.start.isFinite() &&
				range.endInclusive.isFinite() &&
				range.start <= range.endInclusive
		)
		focusable = true
		on<Pressed> {
			it.consume()
			at(it.mouseX)
		}
		on<Dragged> { at(it.mouseX) }
		on<KeyPressed> {
			val direction = direction(it.key)
			if (direction != 0) {
				it.consume()
				change(value + direction * (range.endInclusive - range.start) / 100)
			}
		}
	}

	var format: (Double) -> String = { "%.2f".format(Locale.ROOT, it) }

	private val grip = Animated(0.0, MotionToken.QUICK)

	override fun intrinsicSize(renderer: GuiRenderer) = Size(140.0, 20.0)

	override fun render(renderer: GuiRenderer) {
		val ratio =
			if (range.start == range.endInclusive) 0.0
			else (value - range.start) / (range.endInclusive - range.start)
		val caption = format(value)
		val captionWidth = maxOf(24.0, renderer.stringWidth(caption) * CAPTION_SCALE + 4.0)
		val trackWidth = (measuredWidth - captionWidth - 10.0).coerceAtLeast(0.0)
		val trackY = measuredHeight / 2.0 - 1.0
		roundedRectangle(renderer, 4.0, trackY, trackWidth, 2.0, 1.0, colorScheme.disabled)
		roundedRectangle(renderer, 4.0, trackY, trackWidth * ratio, 2.0, 1.0, if (effectiveEnabled) colorScheme.accent else colorScheme.muted)
		grip.animateTo(if (focused || hovered) 1.0 else 0.0)
		val radius = 3.0 + grip.value
		roundedRectangle(renderer, 4.0 + trackWidth * ratio - radius, trackY + 1.0 - radius, radius * 2, radius * 2, radius, if (effectiveEnabled) colorScheme.accent else colorScheme.muted)
		text(
			renderer,
			caption,
			measuredWidth - renderer.stringWidth(caption) * CAPTION_SCALE,
			(measuredHeight - renderer.fontHeight * CAPTION_SCALE) / 2.0,
			if (effectiveEnabled) colorScheme.text else colorScheme.muted,
			CAPTION_SCALE,
		)
		trackRight = 4.0 + trackWidth
	}

	private var trackRight = 0.0

	private fun change(next: Double) {
		val previous = value
		value = next
		if (value != previous) changed(value)
	}

	private fun at(x: Double) {
		val trackWidth = (trackRight - 4.0).coerceAtLeast(1.0)
		val ratio = (((x - left) / worldScale - 4.0) / trackWidth).coerceIn(0.0, 1.0)
		change(range.start + ratio * (range.endInclusive - range.start))
	}

	private fun direction(key: KeyMapping?) =
		when (key) {
			KeyMapping.KEY_MINUS,
			KeyMapping.KEY_LEFT,
			KeyMapping.KEY_A -> -1
			KeyMapping.KEY_EQUALS,
			KeyMapping.KEY_RIGHT,
			KeyMapping.KEY_D -> 1
			else -> 0
		}

	private companion object {
		const val CAPTION_SCALE = 0.8
	}
}
