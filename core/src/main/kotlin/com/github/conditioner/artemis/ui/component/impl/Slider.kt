package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.Dragged
import com.github.conditioner.artemis.ui.callback.KeyPressed
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.component.ValueComponent
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme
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

	private val glow = Animated(0.0, MotionToken.TOUCH, essential = true)

	private val grip = Animated(0.0, MotionToken.TOUCH)
	private val shownRatio = Animated(ratio(), MotionToken.LINE)

	private fun ratio(): Double {
		val span = range.endInclusive - range.start
		return if (span == 0.0) 0.0 else (value - range.start) / span
	}

	override fun intrinsicSize(renderer: GuiRenderer) = Size(115.0, Theme.CONTROL_HEIGHT)

	override fun render(renderer: GuiRenderer) {
		if (pressed) shownRatio.snapTo(ratio()) else shownRatio.animateTo(ratio())
		val caption = format(value)
		val captionWidth = maxOf(CAPTION_WIDTH, renderer.stringWidth(caption) * Theme.SMALL_SIZE + CAPTION_GAP)
		trackWidth = (measuredWidth - captionWidth - THUMB).coerceAtLeast(1.0)
		glow.animateTo(if (effectiveEnabled && (focused || hovered)) 1.0 else 0.0)
		grip.animateTo(if (!effectiveEnabled) 0.0 else if (pressed) 1.0 else if (hovered) HOVER_GRIP else 0.0)
		val middle = measuredHeight / 2
		val lit = if (effectiveEnabled) colorScheme.white else colorScheme.lineStrong
		val thumbX = trackWidth * shownRatio.value
		val growth = GRIP * grip.value
		val thumb = THUMB + growth
		rectangle(renderer, THUMB / 2, middle - Theme.STROKE / 2, trackWidth, Theme.STROKE, if (effectiveEnabled) colorScheme.lineStrong else colorScheme.line)
		rectangle(renderer, THUMB / 2, middle - Theme.STROKE / 2, thumbX, Theme.STROKE, lit)
		focusRing(renderer, thumbX, middle - THUMB / 2, THUMB, THUMB, THUMB / 2)
		roundedRectangle(renderer, thumbX - growth / 2, middle - thumb / 2, thumb, thumb, thumb / 2, lit)
		text(
			renderer,
			caption,
			measuredWidth - renderer.stringWidth(caption) * Theme.SMALL_SIZE,
			textTop(renderer, Theme.SMALL_SIZE),
			Motion.mix(if (effectiveEnabled) colorScheme.silver else colorScheme.muted, colorScheme.white, glow.value),
			Theme.SMALL_SIZE,
		)
	}

	private var trackWidth = 1.0

	private fun change(next: Double) {
		val previous = value
		value = next
		if (value != previous) changed(value)
	}

	private fun at(x: Double) {
		val ratio = (((x - left) / worldScale - THUMB / 2) / trackWidth).coerceIn(0.0, 1.0)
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
		const val THUMB = 5.5
		const val GRIP = 2.5
		const val HOVER_GRIP = 0.5
		const val CAPTION_WIDTH = 27.0
		const val CAPTION_GAP = 6.0
	}
}
