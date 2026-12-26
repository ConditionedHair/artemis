package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.callback.KeyPressed
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.callback.Submitted
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.component.ValueComponent
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.fitLength
import com.github.conditioner.artemis.ui.render.fitText
import com.github.conditioner.artemis.ui.style.FieldStyles
import com.github.conditioner.artemis.ui.theme.colorScheme
import kotlin.math.abs

class TextField(
	value: String = "",
	var placeholder: String = "",
) : ValueComponent<String, FieldStyles>() {
	var value: String = value
		set(next) {
			field = next
			caret = next.length
			anchor = caret
		}

	var maxLength = 256

	private var caret = value.length
	private var anchor = caret
	private var first = 0
	private var measure: (String) -> Double = { 0.0 }

	private val selectionStart: Int
		get() = minOf(caret, anchor)

	private val selectionEnd: Int
		get() = maxOf(caret, anchor)

	private val space: Double
		get() = measuredWidth - styles.padding.horizontal

	init {
		focusable = true
		on<Pressed> {
			it.consume()
			moveTo(indexAt((it.mouseX - left) / worldScale), select = false)
		}
		on<KeyPressed> { if (type(it)) it.consume() }
	}

	override fun intrinsicSize(renderer: GuiRenderer) = Size(160.0, 24.0)

	override fun render(renderer: GuiRenderer) {
		val outlined = styles.outlined
		styles.backgroundColor?.let {
			surface(renderer, it, if (focused && outlined) styles.focusColor else styles.border?.color)
		}
		if (focused && !outlined) {
			rectangle(renderer, 4.0, measuredHeight - 2, (measuredWidth - 8.0).coerceAtLeast(0.0), 1.0, styles.focusColor)
		}
		measure = { renderer.stringWidth(it).toDouble() }
		revealCaret()
		val textTop = (measuredHeight - renderer.fontHeight) / 2
		val shown = value.drop(first).let { it.take(renderer.fitLength(it, space)) }
		if (focused && anchor != caret) {
			val from = xOf(selectionStart)
			val end = xOf(selectionEnd.coerceAtMost(first + shown.length))
			rectangle(renderer, from, textTop - 1, end - from, renderer.fontHeight + 1.0, colorScheme.cardOnBorder)
		}
		if (value.isNotEmpty()) {
			text(renderer, shown, styles.padding.left, textTop)
		} else if (!focused) {
			text(renderer, renderer.fitText(placeholder, space), styles.padding.left, textTop, colorScheme.muted)
		}
		if (focused) rectangle(renderer, xOf(caret), textTop - 1, 1.0, renderer.fontHeight + 1.0, colorScheme.text)
	}

	private fun xOf(index: Int): Double = styles.padding.left + measure(value.substring(first, index.coerceAtLeast(first)))

	private fun revealCaret() {
		first = first.coerceAtMost(caret)
		while (first < caret && measure(value.substring(first, caret)) > space) first++
		while (first > 0 && measure(value.substring(first - 1)) <= space) first--
	}

	private fun indexAt(x: Double): Int = (first..value.length).minByOrNull { abs(xOf(it) - x) } ?: value.length

	private fun held(vararg keys: KeyMapping): Boolean = screen?.input?.let { keys.any(it::isHeld) } == true

	private fun moveTo(index: Int, select: Boolean): Boolean {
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
}
