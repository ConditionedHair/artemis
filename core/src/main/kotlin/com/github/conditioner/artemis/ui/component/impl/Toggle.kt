package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.component.ChangeListeners
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

class Toggle(var checked: Boolean = false) : Button() {
	private val changes = ChangeListeners<Boolean>()
	private val knob = Animated(if (checked) 1.0 else 0.0, MotionToken.SPRING)
	private val fill = Animated(if (checked) 1.0 else 0.0, MotionToken.QUICK, essential = true)

	init {
		on<Clicked> {
			checked = !checked
			changes.notify(checked)
		}
	}

	fun onChange(listener: (Boolean) -> Unit) = changes.add(listener)

	override fun render(renderer: GuiRenderer) {
		val on = if (checked) 1.0 else 0.0
		knob.animateTo(on)
		fill.animateTo(on)
		val trackWidth = TRACK_WIDTH
		val trackX = measuredWidth - trackWidth - 1.0
		val trackY = (measuredHeight - TRACK_HEIGHT) / 2.0
		if (focused) {
			roundedRectangle(renderer, trackX - 1.5, trackY - 1.5, trackWidth + 3, TRACK_HEIGHT + 3, (TRACK_HEIGHT + 3) / 2, colorScheme.accent)
		}
		val track =
			if (!effectiveEnabled) colorScheme.disabled
			else Motion.mix(if (hovered) colorScheme.hover else colorScheme.disabled, colorScheme.accent, fill.value)
		roundedRectangle(renderer, trackX, trackY, trackWidth, TRACK_HEIGHT, TRACK_HEIGHT / 2, track)
		val thumb = TRACK_HEIGHT - 3.0
		val travel = trackWidth - thumb - 3.0
		roundedRectangle(
			renderer,
			trackX + 1.5 + travel * knob.value,
			trackY + 1.5,
			thumb,
			thumb,
			thumb / 2,
			when {
				!effectiveEnabled -> colorScheme.muted
				else -> Motion.mix(Color(0xd9d6e4), colorScheme.accentInk, fill.value)
			},
		)
		if (text.isNotEmpty()) {
			text(
				renderer,
				renderer.fitText(text, (trackX - 6).coerceAtLeast(0.0)),
				0.0,
				(measuredHeight - renderer.fontHeight) / 2.0,
			)
		}
	}

	override fun intrinsicSize(renderer: GuiRenderer) = Size((if (text.isEmpty()) TRACK_WIDTH + 2 else renderer.stringWidth(text) + TRACK_WIDTH + 8), 20.0)

	companion object {
		const val TRACK_WIDTH = 20.0
		const val TRACK_HEIGHT = 12.0
	}
}
