package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.KeyPressed
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.component.ValueComponent
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.opaque
import java.awt.Color

class Swatches(
	private val colors: List<Color>,
	var value: Color,
) : ValueComponent<Color, ComponentStyles>() {
	private val ring = Animated(selectedIndex().toDouble(), MotionToken.SPRING)

	init {
		focusable = true
		on<Pressed> {
			it.consume()
			pick((((it.mouseX - left) / worldScale) / STEP).toInt())
		}
		on<KeyPressed> {
			when (it.key) {
				KeyMapping.KEY_LEFT -> it.consume(-1)
				KeyMapping.KEY_RIGHT -> it.consume(1)
				else -> Unit
			}
		}
	}

	private fun selectedIndex() =
		colors.indexOfFirst { it.red == value.red && it.green == value.green && it.blue == value.blue }

	override fun intrinsicSize(renderer: GuiRenderer) = Size(colors.size * STEP, 20.0)

	override fun render(renderer: GuiRenderer) {
		val selected = selectedIndex()
		if (selected >= 0) ring.animateTo(selected.toDouble()) else ring.snapTo(-1.0)
		val centreY = measuredHeight / 2
		if (selected >= 0) {
			val cx = STEP / 2 + STEP * ring.value
			roundedRectangle(renderer, cx - 6.0, centreY - 6.0, 12.0, 12.0, 6.0, if (focused) colorScheme.text else colorScheme.accent)
			roundedRectangle(renderer, cx - 5.0, centreY - 5.0, 10.0, 10.0, 5.0, colorScheme.surface)
		}
		colors.forEachIndexed { index, color ->
			val cx = STEP / 2 + STEP * index
			roundedRectangle(renderer, cx - 4.0, centreY - 4.0, 8.0, 8.0, 4.0, colorScheme.line)
			roundedRectangle(renderer, cx - 3.5, centreY - 3.5, 7.0, 7.0, 3.5, color.opaque())
		}
	}

	private fun pick(index: Int) {
		val next = colors[index.coerceIn(0, colors.size - 1)]
		value = next
		changed(next)
	}

	private fun KeyPressed.consume(step: Int) {
		consume()
		pick(maxOf(0, selectedIndex()) + step)
	}

	companion object {
		const val STEP = 13.0
	}
}
