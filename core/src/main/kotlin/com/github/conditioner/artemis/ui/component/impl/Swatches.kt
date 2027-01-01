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
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.faded
import com.github.conditioner.artemis.util.opaque
import java.awt.Color

class Swatches(
	private val colors: List<Color>,
	var value: Color,
) : ValueComponent<Color, ComponentStyles>() {
	private val ring = Animated(selectedIndex().toDouble(), MotionToken.LINE)
	private val ringShown = Animated(if (selectedIndex() >= 0) 1.0 else 0.0, MotionToken.TOUCH, essential = true)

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
		if (selected >= 0) {
			if (ringShown.target > 0.0) ring.animateTo(selected.toDouble()) else ring.snapTo(selected.toDouble())
		}
		ringShown.animateTo(if (selected >= 0) 1.0 else 0.0)
		val centreY = measuredHeight / 2
		focusRing(renderer, 0.0, centreY - 7.0, measuredWidth, 14.0, Theme.CONTROL_RADIUS)
		val ringColor = colorScheme.white.faded(ringShown.value)
		if (ringShown.value > 0.0) outline(renderer, STEP / 2 + STEP * ring.value - 6.0, centreY - 6.0, 12.0, 12.0, 6.0, ringColor)
		colors.forEachIndexed { index, color ->
			val cx = STEP / 2 + STEP * index
			roundedRectangle(renderer, cx - 4.0, centreY - 4.0, 8.0, 8.0, 4.0, color.opaque())
			if (index != selected) outline(renderer, cx - 4.0, centreY - 4.0, 8.0, 8.0, 4.0, colorScheme.lineStrong)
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
