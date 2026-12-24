package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.Color
import java.util.Locale
import kotlin.math.abs

internal fun GuiRenderer.fitText(text: String, width: Double): String {
	if (stringWidth(text) <= width) return text
	if (stringWidth("...") > width) return ""
	return text.take(fitLength(text, width - stringWidth("..."))) + "..."
}

internal fun GuiRenderer.fitLength(text: String, width: Double): Int {
	var fits = 0
	var tooLong = text.length + 1
	while (tooLong - fits > 1) {
		val middle = (fits + tooLong) / 2
		if (stringWidth(text.take(middle)) <= width) fits = middle else tooLong = middle
	}
	return fits
}

class Text(var text: String = "") : Element() {
	var color = Theme.text
	var scale: Double
		get() = scaleX
		set(value) {
			scaleX = value
			scaleY = value
		}

	override fun intrinsicSize(renderer: GuiRenderer) =
		renderer.stringWidth(text).toDouble() to renderer.fontHeight.toDouble()

	override fun draw(renderer: GuiRenderer) {
		super.draw(renderer)
		label(renderer, renderer.fitText(text, measuredWidth), 0.0, 0.0, color)
	}
}

open class Button(var text: String = "", var onClick: () -> Unit = {}) : Container() {
	protected var pressed = false

	init {
		focusable = true
		padding = 6.0
		cornerRadius = Theme.CONTROL_RADIUS
		borderColor = Theme.border
	}

	override fun intrinsicSize(renderer: GuiRenderer): Pair<Double, Double> {
		val content = super.intrinsicSize(renderer)
		return maxOf(72.0, renderer.stringWidth(text) + 20.0, content.first) to
			maxOf(24.0, content.second)
	}

	protected open fun caption() = text

	var primary = false

	private val hoverFade = Animated(0.0, MotionToken.QUICK, essential = true)

	override fun draw(renderer: GuiRenderer) {
		hoverFade.animateTo(if (pressed || focused || hovered) 1.0 else 0.0)
		val idle = if (primary) Theme.accent else background ?: Theme.control
		val active = if (primary) Color(0xd6ccff) else Theme.hover
		val color = if (!effectiveEnabled) Theme.disabled else Motion.mix(idle, active, hoverFade.value)
		if (primary) {
			roundedRectangle(renderer, 0.0, 0.0, measuredWidth, measuredHeight, cornerRadius, color)
		} else {
			surface(renderer, color)
		}
		if (focused && !primary) {
			rectangle(renderer, 4.0, measuredHeight - 2.0, (measuredWidth - 8.0).coerceAtLeast(0.0), 1.0, Theme.accent)
		}
		val caption = renderer.fitText(caption(), measuredWidth - 8.0)
		label(
			renderer,
			caption,
			maxOf(4.0, (measuredWidth - renderer.stringWidth(caption)) / 2),
			(measuredHeight - renderer.fontHeight) / 2,
			when {
				!effectiveEnabled -> Theme.muted
				primary -> Theme.accentInk
				else -> Theme.text
			},
		)
	}

	override fun pointerDown(button: Int, x: Double, y: Double): Boolean {
		if (button != 0) return false
		pressed = true
		return true
	}

	override fun pointerUp(button: Int, x: Double, y: Double) {
		val activate =
			pressed && bounds.contains(x, y) && scene?.containsVisiblePoint(this, x, y) == true
		pressed = false
		if (activate) onClick()
	}

	override fun keyTyped(key: KeyMapping?, char: Char, repeat: Boolean): Boolean {
		if (key != KeyMapping.KEY_ENTER && key != KeyMapping.KEY_SPACE) return false
		if (!repeat) onClick()
		return true
	}

	override fun cancelInput() {
		pressed = false
	}
}

class Toggle(var checked: Boolean = false, var onCheckedChange: (Boolean) -> Unit = {}) : Button() {
	private val knob = Animated(if (checked) 1.0 else 0.0, MotionToken.SPRING)
	private val fill = Animated(if (checked) 1.0 else 0.0, MotionToken.QUICK, essential = true)

	init {
		onClick = {
			checked = !checked
			onCheckedChange(checked)
		}
	}

	override fun draw(renderer: GuiRenderer) {
		val on = if (checked) 1.0 else 0.0
		knob.animateTo(on)
		fill.animateTo(on)
		val trackWidth = TRACK_WIDTH
		val trackX = measuredWidth - trackWidth - 1.0
		val trackY = (measuredHeight - TRACK_HEIGHT) / 2.0
		if (focused) {
			roundedRectangle(renderer, trackX - 1.5, trackY - 1.5, trackWidth + 3, TRACK_HEIGHT + 3, (TRACK_HEIGHT + 3) / 2, Theme.accent)
		}
		val track =
			if (!effectiveEnabled) Theme.disabled
			else Motion.mix(if (hovered) Theme.hover else Theme.disabled, Theme.accent, fill.value)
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
				!effectiveEnabled -> Theme.muted
				else -> Motion.mix(Color(0xd9d6e4), Theme.accentInk, fill.value)
			},
		)
		if (text.isNotEmpty()) {
			label(
				renderer,
				renderer.fitText(text, (trackX - 6).coerceAtLeast(0.0)),
				0.0,
				(measuredHeight - renderer.fontHeight) / 2.0,
			)
		}
	}

	override fun intrinsicSize(renderer: GuiRenderer) =
		(if (text.isEmpty()) TRACK_WIDTH + 2 else renderer.stringWidth(text) + TRACK_WIDTH + 8) to 20.0

	companion object {
		const val TRACK_WIDTH = 20.0
		const val TRACK_HEIGHT = 12.0
	}
}

class Slider(
	value: Double = 0.0,
	val range: ClosedFloatingPointRange<Double> = 0.0..1.0,
	var onValueChange: (Double) -> Unit = {},
) : Element() {
	var value = value.coerceIn(range.start, range.endInclusive)
		set(value) {
			field = value.coerceIn(range.start, range.endInclusive)
		}

	init {
		require(
			range.start.isFinite() &&
				range.endInclusive.isFinite() &&
				range.start <= range.endInclusive
		)
		focusable = true
		cornerRadius = Theme.CONTROL_RADIUS
	}

	var format: (Double) -> String = { "%.2f".format(Locale.ROOT, it) }

	private val grip = Animated(0.0, MotionToken.QUICK)

	override fun intrinsicSize(renderer: GuiRenderer) = 140.0 to 20.0

	override fun draw(renderer: GuiRenderer) {
		val ratio =
			if (range.start == range.endInclusive) 0.0
			else (value - range.start) / (range.endInclusive - range.start)
		val caption = format(value)
		val captionWidth = maxOf(24.0, renderer.stringWidth(caption) * CAPTION_SCALE + 4.0)
		val trackWidth = (measuredWidth - captionWidth - 10.0).coerceAtLeast(0.0)
		val trackY = measuredHeight / 2.0 - 1.0
		roundedRectangle(renderer, 4.0, trackY, trackWidth, 2.0, 1.0, Theme.disabled)
		roundedRectangle(renderer, 4.0, trackY, trackWidth * ratio, 2.0, 1.0, if (effectiveEnabled) Theme.accent else Theme.muted)
		grip.animateTo(if (focused || hovered) 1.0 else 0.0)
		val radius = 3.0 + grip.value
		roundedRectangle(renderer, 4.0 + trackWidth * ratio - radius, trackY + 1.0 - radius, radius * 2, radius * 2, radius, if (effectiveEnabled) Theme.accent else Theme.muted)
		renderer.drawString(
			caption,
			left + (measuredWidth - renderer.stringWidth(caption) * CAPTION_SCALE) * worldScaleX,
			top + (measuredHeight - renderer.fontHeight * CAPTION_SCALE) / 2.0 * worldScaleY,
			worldScaleX * CAPTION_SCALE,
			worldScaleY * CAPTION_SCALE,
			if (effectiveEnabled) Theme.text else Theme.muted,
		)
		trackRight = 4.0 + trackWidth
	}

	private var trackRight = 0.0

	private fun change(next: Double) {
		val previous = value
		value = next
		if (value != previous) onValueChange(value)
	}

	private fun at(x: Double) {
		val trackWidth = (trackRight - 4.0).coerceAtLeast(1.0)
		val ratio = (((x - left) / worldScaleX - 4.0) / trackWidth).coerceIn(0.0, 1.0)
		change(range.start + ratio * (range.endInclusive - range.start))
	}

	override fun pointerDown(button: Int, x: Double, y: Double): Boolean {
		if (button != 0) return false
		at(x)
		return true
	}

	override fun pointerDrag(x: Double, y: Double) = at(x)

	override fun keyTyped(key: KeyMapping?, char: Char, repeat: Boolean): Boolean {
		val direction =
			when (key) {
				KeyMapping.KEY_MINUS,
				KeyMapping.KEY_LEFT,
				KeyMapping.KEY_A -> -1
				KeyMapping.KEY_EQUALS,
				KeyMapping.KEY_RIGHT,
				KeyMapping.KEY_D -> 1
				else -> return false
			}
		change(value + direction * (range.endInclusive - range.start) / 100)
		return true
	}

	companion object {
		const val CAPTION_SCALE = 0.8
	}
}

class Segmented<T>(
	val options: List<T>,
	value: T,
	var label: (T) -> String = { it.toString() },
	var onValueChange: (T) -> Unit = {},
) : Element() {
	var value: T = value
		set(next) {
			field = next
			indicator.animateTo(options.indexOf(next).coerceAtLeast(0).toDouble())
		}

	private val indicator = Animated(options.indexOf(value).coerceAtLeast(0).toDouble(), MotionToken.SPRING)
	private var pressedIndex = -1

	init {
		require(options.isNotEmpty())
		focusable = true
	}

	override fun intrinsicSize(renderer: GuiRenderer) =
		options.size * segmentWidth(renderer) + PAD * 2 to 20.0

	private fun segmentWidth(renderer: GuiRenderer) =
		maxOf(30.0, (options.maxOf { renderer.stringWidth(label(it)) }) * SCALE + 12.0)

	fun fits(renderer: GuiRenderer, width: Double) = intrinsicSize(renderer).first <= width

	override fun draw(renderer: GuiRenderer) {
		val segment = (measuredWidth - PAD * 2) / options.size
		roundedRectangle(renderer, 0.0, 0.0, measuredWidth, measuredHeight, Theme.CONTROL_RADIUS, if (focused) Theme.accent else Theme.border)
		roundedRectangle(renderer, Theme.STROKE, Theme.STROKE, measuredWidth - Theme.STROKE * 2, measuredHeight - Theme.STROKE * 2, Theme.CONTROL_RADIUS - Theme.STROKE, Theme.ink)
		roundedRectangle(renderer, PAD + segment * indicator.value, PAD, segment, measuredHeight - PAD * 2, Theme.CONTROL_RADIUS - 1.5, Color(0x2a2838))
		val current = options.indexOf(value)
		options.forEachIndexed { index, option ->
			val text = renderer.fitText(label(option), segment / SCALE - 4.0)
			val textWidth = renderer.stringWidth(text) * SCALE
			renderer.drawString(
				text,
				left + (PAD + segment * index + (segment - textWidth) / 2) * worldScaleX,
				top + (measuredHeight - renderer.fontHeight * SCALE) / 2 * worldScaleY,
				worldScaleX * SCALE,
				worldScaleY * SCALE,
				when {
					!effectiveEnabled -> Theme.disabled
					index == current -> Theme.text
					else -> Theme.muted
				},
			)
		}
	}

	private fun indexAt(x: Double): Int {
		val local = (x - left) / worldScaleX - PAD
		return (local / ((measuredWidth - PAD * 2) / options.size)).toInt().coerceIn(0, options.size - 1)
	}

	private fun select(index: Int) {
		val next = options[index.coerceIn(0, options.size - 1)]
		if (next == value) return
		value = next
		onValueChange(next)
	}

	override fun pointerDown(button: Int, x: Double, y: Double): Boolean {
		if (button != 0) return false
		pressedIndex = indexAt(x)
		return true
	}

	override fun pointerUp(button: Int, x: Double, y: Double) {
		if (pressedIndex >= 0 && bounds.contains(x, y)) select(indexAt(x))
		pressedIndex = -1
	}

	override fun cancelInput() {
		pressedIndex = -1
	}

	override fun keyTyped(key: KeyMapping?, char: Char, repeat: Boolean): Boolean {
		val step =
			when (key) {
				KeyMapping.KEY_LEFT,
				KeyMapping.KEY_A -> -1
				KeyMapping.KEY_RIGHT,
				KeyMapping.KEY_D -> 1
				else -> return false
			}
		select(options.indexOf(value) + step)
		return true
	}

	companion object {
		private const val PAD = 1.5
		private const val SCALE = 0.8
	}
}

class Swatches(
	val colors: List<Color>,
	var value: Color,
	var onPick: (Color) -> Unit = {},
) : Element() {
	private val ring = Animated(selectedIndex().toDouble(), MotionToken.SPRING)

	init {
		focusable = true
	}

	private fun selectedIndex() =
		colors.indexOfFirst { it.red == value.red && it.green == value.green && it.blue == value.blue }

	override fun intrinsicSize(renderer: GuiRenderer) = colors.size * STEP to 20.0

	override fun draw(renderer: GuiRenderer) {
		val selected = selectedIndex()
		if (selected >= 0) ring.animateTo(selected.toDouble()) else ring.snapTo(-1.0)
		val centreY = measuredHeight / 2
		if (selected >= 0) {
			val cx = STEP / 2 + STEP * ring.value
			roundedRectangle(renderer, cx - 6.0, centreY - 6.0, 12.0, 12.0, 6.0, if (focused) Theme.text else Theme.accent)
			roundedRectangle(renderer, cx - 5.0, centreY - 5.0, 10.0, 10.0, 5.0, Theme.surface)
		}
		colors.forEachIndexed { index, color ->
			val cx = STEP / 2 + STEP * index
			roundedRectangle(renderer, cx - 4.0, centreY - 4.0, 8.0, 8.0, 4.0, Theme.line)
			roundedRectangle(renderer, cx - 3.5, centreY - 3.5, 7.0, 7.0, 3.5, Color(color.red, color.green, color.blue))
		}
	}

	private fun pick(index: Int) {
		val next = colors[index.coerceIn(0, colors.size - 1)]
		value = next
		onPick(next)
	}

	override fun pointerDown(button: Int, x: Double, y: Double): Boolean {
		if (button != 0) return false
		pick((((x - left) / worldScaleX) / STEP).toInt())
		return true
	}

	override fun keyTyped(key: KeyMapping?, char: Char, repeat: Boolean): Boolean {
		val step =
			when (key) {
				KeyMapping.KEY_LEFT -> -1
				KeyMapping.KEY_RIGHT -> 1
				else -> return false
			}
		pick(maxOf(0, selectedIndex()) + step)
		return true
	}

	companion object {
		const val STEP = 13.0
	}
}

class Choice<T>(
	val options: List<T>,
	var value: T,
	var label: (T) -> String = { it.toString() },
	var onValueChange: (T) -> Unit = {},
) : Button() {
	init {
		onClick = {
			if (options.isNotEmpty()) {
				val next = options[(options.indexOf(value) + 1) % options.size]
				if (next != value) {
					value = next
					onValueChange(next)
				}
			}
		}
	}

	override fun caption() = "${label(value)}  >"

	override fun intrinsicSize(renderer: GuiRenderer) =
		maxOf(90.0, (options.maxOfOrNull { renderer.stringWidth(label(it)) } ?: 0) + 24.0) to
			24.0
}

class TextField(
	value: String = "",
	var placeholder: String = "",
	var onValueChange: (String) -> Unit = {},
) : Element() {
	var value: String = value
		set(next) {
			field = next
			caret = next.length
			anchor = caret
		}

	var maxLength = 256
	var onSubmit: () -> Unit = {}

	var leadingInset = 6.0
	var outlined = false

	private var caret = value.length
	private var anchor = caret
	private var first = 0
	private var measure: (String) -> Double = { 0.0 }

	private val selectionStart: Int
		get() = minOf(caret, anchor)

	private val selectionEnd: Int
		get() = maxOf(caret, anchor)

	private val space: Double
		get() = measuredWidth - leadingInset - 6

	init {
		focusable = true
		cornerRadius = Theme.CONTROL_RADIUS
		borderColor = Theme.border
	}

	override fun intrinsicSize(renderer: GuiRenderer) = 160.0 to 24.0

	override fun draw(renderer: GuiRenderer) {
		if (outlined) borderColor = if (focused) Theme.accent else Theme.border
		surface(renderer, background ?: Theme.control)
		if (focused && !outlined) {
			rectangle(renderer, 4.0, measuredHeight - 2, (measuredWidth - 8.0).coerceAtLeast(0.0), 1.0, Theme.accent)
		}
		measure = { renderer.stringWidth(it).toDouble() }
		revealCaret()
		val top = (measuredHeight - renderer.fontHeight) / 2
		val shown = value.drop(first).let { it.take(renderer.fitLength(it, space)) }
		if (focused && anchor != caret) {
			val from = xOf(selectionStart)
			val end = xOf(selectionEnd.coerceAtMost(first + shown.length))
			rectangle(renderer, from, top - 1, end - from, renderer.fontHeight + 1.0, Theme.cardOnBorder)
		}
		if (value.isNotEmpty()) {
			label(renderer, shown, leadingInset, top)
		} else if (!focused) {
			label(renderer, renderer.fitText(placeholder, space), leadingInset, top, Theme.muted)
		}
		if (focused) rectangle(renderer, xOf(caret), top - 1, 1.0, renderer.fontHeight + 1.0, Theme.text)
	}

	private fun xOf(index: Int): Double = leadingInset + measure(value.substring(first, index.coerceAtLeast(first)))

	private fun revealCaret() {
		first = first.coerceAtMost(caret)
		while (first < caret && measure(value.substring(first, caret)) > space) first++
		while (first > 0 && measure(value.substring(first - 1)) <= space) first--
	}

	override fun pointerDown(button: Int, x: Double, y: Double): Boolean {
		if (button != 0) return false
		val local = (x - left) / worldScaleX
		moveTo((first..value.length).minByOrNull { abs(xOf(it) - local) } ?: value.length, select = false)
		return true
	}

	private fun held(vararg keys: KeyMapping): Boolean = scene?.let { keys.any(it::isHeld) } == true

	private fun moveTo(index: Int, select: Boolean): Boolean {
		caret = index.coerceIn(0, value.length)
		if (!select) anchor = caret
		return true
	}

	private fun replaceSelection(text: String): Boolean {
		val room = maxLength - (value.length - (selectionEnd - selectionStart))
		val inserted = text.filterNot(Char::isISOControl).take(room.coerceAtLeast(0))
		val position = selectionStart + inserted.length
		val next = value.replaceRange(selectionStart, selectionEnd, inserted)
		val changed = next != value
		value = next
		moveTo(position, select = false)
		if (changed) onValueChange(next)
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

	override fun keyTyped(key: KeyMapping?, char: Char, repeat: Boolean): Boolean {
		val select = held(KeyMapping.KEY_LSHIFT, KeyMapping.KEY_RSHIFT)
		val command =
			held(KeyMapping.KEY_LCONTROL, KeyMapping.KEY_RCONTROL, KeyMapping.KEY_LMETA, KeyMapping.KEY_RMETA) &&
				!held(KeyMapping.KEY_LALT, KeyMapping.KEY_RALT)
		return when {
			key == KeyMapping.KEY_TAB || key == KeyMapping.KEY_ESCAPE -> false
			key == KeyMapping.KEY_ENTER -> {
				if (!repeat) onSubmit()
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
			char.isISOControl() -> false
			else -> replaceSelection(char.toString())
		}
	}
}

class ColorField(var value: Color = Color.WHITE, var onValueChange: (Color) -> Unit = {}) :
	Element() {
	private var channel = 0

	init {
		focusable = true
		cornerRadius = Theme.CONTROL_RADIUS
	}

	override fun intrinsicSize(renderer: GuiRenderer) = 160.0 to 48.0

	override fun draw(renderer: GuiRenderer) {
		surface(renderer, Theme.surface)
		val components = intArrayOf(value.red, value.green, value.blue, value.alpha)
		val colors =
			arrayOf(Color(220, 80, 80), Color(80, 210, 110), Color(80, 140, 240), Theme.text)
		components.forEachIndexed { index, component ->
			val y = index * measuredHeight / 4
			rectangle(
				renderer,
				24.0,
				y + 2,
				maxOf(0.0, measuredWidth - 28),
				maxOf(0.0, measuredHeight / 4 - 4),
				Theme.disabled,
			)
			rectangle(
				renderer,
				24.0,
				y + 2,
				(measuredWidth - 28).coerceAtLeast(0.0) * component / 255,
				measuredHeight / 4 - 4,
				colors[index],
			)
			label(renderer, "RGBA"[index].toString(), 4.0, y + 1, colors[index])
		}
	}

	private fun change(x: Double) {
		val local = (x - left) / worldScaleX
		val amount =
			(((local - 24) / maxOf(1.0, measuredWidth - 28)).coerceIn(0.0, 1.0) * 255).toInt()
		val parts = intArrayOf(value.red, value.green, value.blue, value.alpha)
		parts[channel] = amount
		val next = Color(parts[0], parts[1], parts[2], parts[3])
		if (next != value) {
			value = next
			onValueChange(value)
		}
	}

	override fun pointerDown(button: Int, x: Double, y: Double): Boolean {
		if (button != 0) return false
		channel = (((y - top) / maxOf(1.0, bottom - top)) * 4).toInt().coerceIn(0, 3)
		change(x)
		return true
	}

	override fun pointerDrag(x: Double, y: Double) = change(x)
}
