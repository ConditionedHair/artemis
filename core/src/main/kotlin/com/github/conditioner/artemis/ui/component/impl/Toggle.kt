package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.component.ChangeListeners
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.motion.Span
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.withAlpha

class Toggle(var checked: Boolean = false) : Button() {
	private val changes = ChangeListeners<Boolean>()
	private val knob = Span(restingLeft(), restingLeft() + THUMB, MotionToken.LEAD, MotionToken.LINE)
	private val fill = Animated(if (checked) 1.0 else 0.0, MotionToken.TOUCH, essential = true)

	init {
		on<Clicked> {
			checked = !checked
			changes.notify(checked)
		}
	}

	private fun restingLeft() = if (checked) TRACK_WIDTH - INSET - THUMB else INSET

	fun onChange(listener: (Boolean) -> Unit) = changes.add(listener)

	override fun intrinsicSize(renderer: GuiRenderer) =
		Size(if (text.isEmpty()) TRACK_WIDTH else renderer.stringWidth(text) * styles.fontSize + TRACK_WIDTH + GAP, HIT_HEIGHT)

	override fun render(renderer: GuiRenderer) {
		val on = if (checked) 1.0 else 0.0
		knob.moveTo(restingLeft(), restingLeft() + THUMB)
		fill.animateTo(on)
		val x = measuredWidth - TRACK_WIDTH
		val y = (measuredHeight - TRACK_HEIGHT) / 2
		val radius = TRACK_HEIGHT / 2
		focusRing(renderer, x, y, TRACK_WIDTH, TRACK_HEIGHT, radius)
		if (fill.value < 1.0) {
			val edge = if (effectiveEnabled) Motion.mix(colorScheme.lineStrong, colorScheme.white, highlight) else colorScheme.line
			outline(renderer, x, y, TRACK_WIDTH, TRACK_HEIGHT, radius, edge)
		}
		val white = if (effectiveEnabled) colorScheme.white else colorScheme.line
		if (fill.value > 0.0) {
			roundedRectangle(renderer, x, y, TRACK_WIDTH, TRACK_HEIGHT, radius, white.withAlpha((255 * fill.value).toInt()))
		}
		val thumb = Motion.mix(if (effectiveEnabled) colorScheme.muted else colorScheme.line, colorScheme.onWhite, (fill.value - INK_START) / INK_SPAN)
		val reach = Motion.travel(PRESS_REACH * pressure)
		val thumbLeft = knob.start - if (checked) reach else 0.0
		roundedRectangle(renderer, x + thumbLeft, y + INSET, knob.end - knob.start + reach, THUMB, THUMB / 2, thumb)
		if (text.isEmpty()) return
		val size = styles.fontSize
		text(renderer, renderer.fitText(text, (x - GAP).coerceAtLeast(0.0) / size), 0.0, textTop(renderer, size), size = size)
	}

	companion object {
		const val TRACK_WIDTH = 19.0
		private const val TRACK_HEIGHT = 10.0
		private const val HIT_HEIGHT = 18.0
		private const val THUMB = 6.0
		private const val INSET = (TRACK_HEIGHT - THUMB) / 2
		private const val PRESS_REACH = 2.0
		private const val GAP = 6.0
		private const val INK_START = 0.3
		private const val INK_SPAN = 0.15
	}
}
