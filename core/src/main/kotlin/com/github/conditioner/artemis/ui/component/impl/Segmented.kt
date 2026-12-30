package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.KeyPressed
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.component.ValueComponent
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.render.Glyphs
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

class Segmented<T>(
	private val options: List<T>,
	value: T,
	private val glyph: ((T) -> GlyphShape)? = null,
	private val label: (T) -> String = { it.toString() },
) : ValueComponent<T, ComponentStyles>() {
	var value: T = value
		set(next) {
			field = next
			indicator.animateTo(options.indexOf(next).coerceAtLeast(0).toDouble())
		}

	private val indicator = Animated(options.indexOf(value).coerceAtLeast(0).toDouble(), MotionToken.SPRING)

	init {
		require(options.isNotEmpty())
		focusable = true
		on<Pressed> { it.consume() }
		on<Clicked> { select(indexAt(it.mouseX)) }
		on<KeyPressed> {
			val step = step(it.key)
			if (step != 0) {
				it.consume()
				select(options.indexOf(value) + step)
			}
		}
	}

	override fun intrinsicSize(renderer: GuiRenderer) = Size(options.size * segmentWidth(renderer) + PAD * 2, 20.0)

	private fun segmentWidth(renderer: GuiRenderer) =
		maxOf(30.0, (options.maxOf { renderer.stringWidth(label(it)) }) * SCALE + 12.0)

	fun fits(renderer: GuiRenderer, width: Double) = intrinsicSize(renderer).width <= width

	override fun render(renderer: GuiRenderer) {
		val segment = (measuredWidth - PAD * 2) / options.size
		roundedRectangle(renderer, 0.0, 0.0, measuredWidth, measuredHeight, Theme.CONTROL_RADIUS, if (focused) colorScheme.accent else colorScheme.border)
		roundedRectangle(renderer, Theme.STROKE, Theme.STROKE, measuredWidth - Theme.STROKE * 2, measuredHeight - Theme.STROKE * 2, Theme.CONTROL_RADIUS - Theme.STROKE, colorScheme.ink)
		roundedRectangle(renderer, PAD + segment * indicator.value, PAD, segment, measuredHeight - PAD * 2, Theme.CONTROL_RADIUS - 1.5, Color(0x2a2838))
		val current = options.indexOf(value)
		options.forEachIndexed { index, option ->
			val color =
				when {
					!effectiveEnabled -> colorScheme.disabled
					index == current -> colorScheme.text
					else -> colorScheme.muted
				}
			if (glyph != null) {
				Glyphs.draw(
					renderer,
					glyph(option),
					left + (PAD + segment * index + (segment - GLYPH_SIZE) / 2) * worldScale,
					top + (measuredHeight - GLYPH_SIZE) / 2 * worldScale,
					GLYPH_SIZE * worldScale,
					color,
				)
				return@forEachIndexed
			}
			val text = renderer.fitText(label(option), segment / SCALE - 4.0)
			val textWidth = renderer.stringWidth(text) * SCALE
			renderer.drawString(
				text,
				left + (PAD + segment * index + (segment - textWidth) / 2) * worldScale,
				top + (measuredHeight - renderer.fontHeight * SCALE) / 2 * worldScale,
				worldScale * SCALE,
				worldScale * SCALE,
				color,
			)
		}
	}

	private fun indexAt(x: Double): Int {
		val local = (x - left) / worldScale - PAD
		return (local / ((measuredWidth - PAD * 2) / options.size)).toInt().coerceIn(0, options.size - 1)
	}

	private fun select(index: Int) {
		val next = options[index.coerceIn(0, options.size - 1)]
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
		const val PAD = 1.5
		const val SCALE = 0.8
		const val GLYPH_SIZE = 11.0
	}
}
