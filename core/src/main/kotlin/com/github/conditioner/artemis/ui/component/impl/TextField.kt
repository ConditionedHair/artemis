package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.KeyPressed
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.callback.Submitted
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.component.ValueComponent
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.render.Glyphs
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.fitLength
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.faded
import kotlin.math.abs

class TextField(
	value: String = "",
	private val placeholder: String = "",
	private val prefix: String = "",
	private val glyph: GlyphShape? = null,
) : ValueComponent<String, ComponentStyles>() {
	var value: String = value
		set(next) {
			field = next
			caret = next.length
			anchor = caret
		}

	var maxLength = 256

	private val edge = Animated(0.0, MotionToken.TOUCH, essential = true)
	private val focusLine = Animated(0.0, MotionToken.ARRIVE)
	private var caretNanos = Motion.now()
	private var caret = value.length
	private var anchor = caret
	private var first = 0
	private var measure: (String) -> Double = { 0.0 }

	private val selectionStart: Int
		get() = minOf(caret, anchor)

	private val selectionEnd: Int
		get() = maxOf(caret, anchor)

	private val textLeft: Double
		get() = if (glyph != null) GLYPH_SPACE else if (prefix.isNotEmpty()) PREFIX_SPACE else 0.0

	private val space: Double
		get() = measuredWidth - textLeft

	init {
		focusable = true
		style { fontSize = Theme.BODY_SIZE }
		on<Pressed> {
			it.consume()
			moveTo(indexAt((it.mouseX - left) / worldScale), select = false)
		}
		on<KeyPressed> { if (type(it)) it.consume() }
	}

	override fun intrinsicSize(renderer: GuiRenderer) = Size(115.0, Theme.CONTROL_HEIGHT)

	override fun render(renderer: GuiRenderer) {
		val size = styles.fontSize
		val textTop = textTop(renderer, size)
		val textHeight = renderer.fontHeight * size
		edge.animateTo(if (hovered && !focused) 1.0 else 0.0)
		if (!focused) caretNanos = Motion.now()
		focusLine.animateTo(if (focused) 1.0 else 0.0)
		val line = Motion.mix(colorScheme.lineStrong, colorScheme.white, edge.value)
		rectangle(renderer, 0.0, measuredHeight - Theme.STROKE, measuredWidth, Theme.STROKE, line)
		val focusHeight = Theme.STROKE * 2
		rectangle(renderer, 0.0, measuredHeight - focusHeight, measuredWidth * focusLine.value, focusHeight, colorScheme.white)
		glyph?.let {
			val glyphTop = top + (measuredHeight - GLYPH_SIZE) / 2 * worldScale
			Glyphs.draw(renderer, it, left, glyphTop, GLYPH_SIZE * worldScale, colorScheme.muted)
		}
		if (prefix.isNotEmpty()) text(renderer, prefix, 0.0, textTop, colorScheme.muted, size)
		measure = { renderer.stringWidth(it) * size }
		revealCaret()
		val shown = value.drop(first).let { it.take(renderer.fitLength(it, space / size)) }
		if (focused && anchor != caret) {
			val from = xOf(selectionStart)
			val end = xOf(selectionEnd.coerceAtMost(first + shown.length))
			rectangle(renderer, from, textTop, end - from, textHeight, colorScheme.lineStrong)
		}
		if (value.isNotEmpty()) {
			text(renderer, shown, textLeft, textTop, size = size)
		} else if (!focused) {
			text(renderer, renderer.fitText(placeholder, space / size), textLeft, textTop, colorScheme.muted, size)
		}
		if (focused) rectangle(renderer, xOf(caret), textTop, Theme.STROKE, textHeight, colorScheme.white.faded(caretOpacity()))
	}

	private fun caretOpacity(): Double {
		if (Motion.reduced) return 1.0
		val phase = (Motion.now() - caretNanos) / 1_000_000.0 % CARET_CYCLE
		return when {
			phase < CARET_SHOWN -> 1.0
			phase < CARET_SHOWN + CARET_FADE -> 1 - (phase - CARET_SHOWN) / CARET_FADE
			phase < CARET_CYCLE - CARET_FADE -> 0.0
			else -> (phase - CARET_CYCLE + CARET_FADE) / CARET_FADE
		}
	}

	private fun xOf(index: Int): Double = textLeft + measure(value.substring(first, index.coerceAtLeast(first)))

	private fun revealCaret() {
		first = first.coerceAtMost(caret)
		while (first < caret && measure(value.substring(first, caret)) > space) first++
		while (first > 0 && measure(value.substring(first - 1)) <= space) first--
	}

	private fun indexAt(x: Double): Int = (first..value.length).minByOrNull { abs(xOf(it) - x) } ?: value.length

	private fun held(vararg keys: KeyMapping): Boolean = screen?.input?.let { keys.any(it::isHeld) } == true

	private fun moveTo(index: Int, select: Boolean): Boolean {
		caretNanos = Motion.now()
		caret = index.coerceIn(0, value.length)
		if (!select) anchor = caret
		return true
	}

	private fun replaceSelection(replacement: String): Boolean {
		val room = maxLength - (value.length - (selectionEnd - selectionStart))
		val inserted = replacement.filterNot(Char::isISOControl).take(room.coerceAtLeast(0))
		val position = selectionStart + inserted.length
		val next = value.replaceRange(selectionStart, selectionEnd, inserted)
		val changed = next != value
		value = next
		moveTo(position, select = false)
		if (changed) changed(next)
		return true
	}

	private fun erase(offset: Int): Boolean {
		if (anchor == caret) anchor = (caret + offset).coerceIn(0, value.length)
		return replaceSelection("")
	}

	private fun copySelection() {
		if (anchor != caret) ArtemisClient.platform.clipboard = value.substring(selectionStart, selectionEnd)
	}

	private fun shortcut(key: KeyMapping?): Boolean {
		when (key) {
			KeyMapping.KEY_A -> {
				anchor = 0
				caret = value.length
			}
			KeyMapping.KEY_C -> copySelection()
			KeyMapping.KEY_X -> {
				copySelection()
				if (anchor != caret) replaceSelection("")
			}
			KeyMapping.KEY_V -> replaceSelection(ArtemisClient.platform.clipboard)
			else -> return false
		}
		return true
	}

	private fun type(typed: KeyPressed): Boolean {
		val key = typed.key
		val select = held(KeyMapping.KEY_LSHIFT, KeyMapping.KEY_RSHIFT)
		val command =
			held(KeyMapping.KEY_LCONTROL, KeyMapping.KEY_RCONTROL, KeyMapping.KEY_LMETA, KeyMapping.KEY_RMETA) &&
				!held(KeyMapping.KEY_LALT, KeyMapping.KEY_RALT)
		return when {
			key == KeyMapping.KEY_TAB || key == KeyMapping.KEY_ESCAPE -> false
			key == KeyMapping.KEY_ENTER -> {
				if (!typed.repeated) emit(Submitted())
				true
			}
			key == KeyMapping.KEY_BACKSPACE -> erase(-1)
			key == KeyMapping.KEY_DELETE -> erase(1)
			key == KeyMapping.KEY_LEFT -> moveTo(caret - 1, select)
			key == KeyMapping.KEY_RIGHT -> moveTo(caret + 1, select)
			key == KeyMapping.KEY_HOME -> moveTo(0, select)
			key == KeyMapping.KEY_END -> moveTo(value.length, select)
			key == KeyMapping.KEY_UP || key == KeyMapping.KEY_DOWN -> false
			command -> shortcut(key)
			typed.character.isISOControl() -> false
			else -> replaceSelection(typed.character.toString())
		}
	}

	private companion object {
		const val CARET_CYCLE = 1100.0
		const val CARET_SHOWN = 550.0
		const val CARET_FADE = 120.0
		const val GLYPH_SIZE = 9.0
		const val GLYPH_SPACE = 15.0
		const val PREFIX_SPACE = 12.0
	}
}
