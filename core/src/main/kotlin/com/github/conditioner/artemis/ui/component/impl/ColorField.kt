package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.callback.Dragged
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.component.ValueComponent
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

class ColorField(var value: Color = Color.WHITE) : ValueComponent<Color, ComponentStyles>() {
	private var channel = 0
	private val shown = channels().map { Animated(it.toDouble(), MotionToken.LINE) }

	init {
		focusable = true
		on<Pressed> {
			it.consume()
			channel = (((it.mouseY - top) / maxOf(1.0, bottom - top)) * 4).toInt().coerceIn(0, 3)
			change(it.mouseX)
		}
		on<Dragged> { change(it.mouseX) }
	}

	override fun intrinsicSize(renderer: GuiRenderer) = Size(160.0, 56.0)

	private val trackWidth: Double
		get() = maxOf(1.0, measuredWidth - LABEL_WIDTH - VALUE_WIDTH - THUMB)

	private fun channels() = intArrayOf(value.red, value.green, value.blue, value.alpha)

	override fun render(renderer: GuiRenderer) {
		val rowHeight = measuredHeight / 4
		channels().forEachIndexed { index, component ->
			val top = index * rowHeight
			val textTop = top + (rowHeight - renderer.fontHeight * Theme.SMALL_SIZE) / 2
			val lineTop = top + (rowHeight - Theme.STROKE) / 2
			if (pressed) shown[index].snapTo(component.toDouble()) else shown[index].animateTo(component.toDouble())
			val reach = trackWidth * shown[index].value / 255
			text(renderer, "RGBA"[index].toString(), 0.0, textTop, colorScheme.muted, Theme.SMALL_SIZE)
			rectangle(renderer, LABEL_WIDTH + THUMB / 2, lineTop, trackWidth, Theme.STROKE, colorScheme.lineStrong)
			rectangle(renderer, LABEL_WIDTH + THUMB / 2, lineTop, reach, Theme.STROKE, colorScheme.white)
			roundedRectangle(renderer, LABEL_WIDTH + reach, top + (rowHeight - THUMB) / 2, THUMB, THUMB, THUMB / 2, colorScheme.white)
			val caption = component.toString()
			val captionLeft = measuredWidth - renderer.stringWidth(caption) * Theme.SMALL_SIZE
			text(renderer, caption, captionLeft, textTop, colorScheme.silver, Theme.SMALL_SIZE)
		}
	}

	private fun change(x: Double) {
		val local = (x - left) / worldScale - LABEL_WIDTH - THUMB / 2
		val parts = channels()
		parts[channel] = ((local / trackWidth).coerceIn(0.0, 1.0) * 255).toInt()
		val next = Color(parts[0], parts[1], parts[2], parts[3])
		if (next != value) {
			value = next
			changed(value)
		}
	}

	private companion object {
		const val LABEL_WIDTH = 12.0
		const val VALUE_WIDTH = 24.0
		const val THUMB = 5.5
	}
}
