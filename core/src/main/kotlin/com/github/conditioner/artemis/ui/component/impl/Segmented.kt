package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.Clicked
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

class Segmented<T>(
	private val options: List<T>,
	value: T,
	private val label: (T) -> String = { it.toString() },
) : ValueComponent<T, ComponentStyles>() {
	private class Segment(val start: Double, val width: Double)

	var value: T = value
		set(next) {
			field = next
			slide.animateTo(selectedIndex().toDouble())
		}

	private val slide = Animated(options.indexOf(value).coerceAtLeast(0).toDouble(), MotionToken.LINE)
	private var segments = emptyList<Segment>()

	init {
		require(options.isNotEmpty())
		focusable = true
		style { fontSize = Theme.BODY_SIZE }
		on<Pressed> { it.consume() }
		on<Clicked> { select(indexAt((it.mouseX - left) / worldScale)) }
		on<KeyPressed> {
			val step = step(it.key)
			if (step != 0) {
				it.consume()
				select(options.indexOf(value) + step)
			}
		}
	}

	private fun selectedIndex() = options.indexOf(value).coerceAtLeast(0)

	private fun segments(renderer: GuiRenderer): List<Segment> {
		var x = 0.0
		return options.map { option ->
			val width = renderer.stringWidth(label(option)) * styles.fontSize
			Segment(x, width).also { x += width + GAP }
		}
	}

	override fun intrinsicSize(renderer: GuiRenderer) =
		Size(segments(renderer).last().let { it.start + it.width }, Theme.CONTROL_HEIGHT)

	fun fits(renderer: GuiRenderer, width: Double) = intrinsicSize(renderer).width <= width

	override fun render(renderer: GuiRenderer) {
		segments = segments(renderer)
		focusRing(renderer, 0.0, 2.0, measuredWidth, measuredHeight - 4.0, Theme.CONTROL_RADIUS)
		val current = options.indexOf(value)
		options.forEachIndexed { index, option ->
			val chosen = effectiveEnabled && index == current
			val color = if (chosen) colorScheme.white else colorScheme.muted
			text(renderer, label(option), segments[index].start, textTop(renderer, styles.fontSize), color, styles.fontSize)
		}
		val from = segments[slide.value.toInt().coerceIn(segments.indices)]
		val to = segments[(slide.value.toInt() + 1).coerceIn(segments.indices)]
		val share = slide.value - slide.value.toInt()
		rectangle(
			renderer,
			Motion.mix(from.start, to.start, share),
			measuredHeight - UNDERLINE_RISE,
			Motion.mix(from.width, to.width, share),
			Theme.STROKE,
			if (effectiveEnabled) colorScheme.white else colorScheme.line,
		)
	}

	private fun indexAt(x: Double) = segments.indexOfFirst { x < it.start + it.width + GAP / 2 }.let { if (it < 0) options.lastIndex else it }

	private fun select(index: Int) {
		val next = options[index.coerceIn(options.indices)]
		if (next == value) return
		value = next
		changed(next)
	}

	private fun step(key: KeyMapping?) =
		when (key) {
			KeyMapping.KEY_LEFT,
			KeyMapping.KEY_A -> -1
			KeyMapping.KEY_RIGHT,
			KeyMapping.KEY_D -> 1
			else -> 0
		}

	private companion object {
		const val GAP = 11.0
		const val UNDERLINE_RISE = 2.0
	}
}
