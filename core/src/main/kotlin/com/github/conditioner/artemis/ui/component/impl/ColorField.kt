package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.callback.Dragged
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.component.ValueComponent
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

class ColorField(var value: Color = Color.WHITE) : ValueComponent<Color, ComponentStyles>() {
	private var channel = 0

	init {
		focusable = true
		style {
			backgroundColor = colorScheme.surface
			borderRadius = Theme.CONTROL_RADIUS
		}
		on<Pressed> {
			it.consume()
			channel = (((it.mouseY - top) / maxOf(1.0, bottom - top)) * 4).toInt().coerceIn(0, 3)
			change(it.mouseX)
		}
		on<Dragged> { change(it.mouseX) }
	}

	override fun intrinsicSize(renderer: GuiRenderer) = Size(160.0, 48.0)

	override fun render(renderer: GuiRenderer) {
		super.render(renderer)
		val components = intArrayOf(value.red, value.green, value.blue, value.alpha)
		val colors =
			arrayOf(Color(220, 80, 80), Color(80, 210, 110), Color(80, 140, 240), colorScheme.text)
		components.forEachIndexed { index, component ->
			val y = index * measuredHeight / 4
			rectangle(
				renderer,
				24.0,
				y + 2,
				maxOf(0.0, measuredWidth - 28),
				maxOf(0.0, measuredHeight / 4 - 4),
				colorScheme.disabled,
			)
			rectangle(
				renderer,
				24.0,
				y + 2,
				(measuredWidth - 28).coerceAtLeast(0.0) * component / 255,
				measuredHeight / 4 - 4,
				colors[index],
			)
			text(renderer, "RGBA"[index].toString(), 4.0, y + 1, colors[index])
		}
	}

	private fun change(x: Double) {
		val local = (x - left) / worldScale
		val amount =
			(((local - 24) / maxOf(1.0, measuredWidth - 28)).coerceIn(0.0, 1.0) * 255).toInt()
		val parts = intArrayOf(value.red, value.green, value.blue, value.alpha)
		parts[channel] = amount
		val next = Color(parts[0], parts[1], parts[2], parts[3])
		if (next != value) {
			value = next
			changed(value)
		}
	}
}
