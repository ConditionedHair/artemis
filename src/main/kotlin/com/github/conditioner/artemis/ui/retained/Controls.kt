package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.Color

private fun GuiRenderer.fitText(text: String, width: Double): String {
    if (getStringWidth(text) <= width) return text
    if (getStringWidth("...") > width) return ""
    var end = text.length
    while (end > 0 && getStringWidth(text.take(end) + "...") > width) end--
    return text.take(end) + "..."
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
        renderer.getStringWidth(text).toDouble() to renderer.fontHeight.toDouble()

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
    }

    override fun intrinsicSize(renderer: GuiRenderer): Pair<Double, Double> {
        val content = super.intrinsicSize(renderer)
        return maxOf(72.0, renderer.getStringWidth(text) + 20.0, content.first) to
            maxOf(24.0, content.second)
    }

    protected open fun caption() = text

    override fun draw(renderer: GuiRenderer) {
        val color =
            when {
                !effectiveEnabled -> Theme.disabled
                pressed || focused || hovered -> Theme.hover
                else -> background ?: Theme.control
            }
        rectangle(renderer, 0.0, 0.0, measuredWidth, measuredHeight, color)
        if (focused) {
            rectangle(renderer, 0.0, measuredHeight - 1.0, measuredWidth, 1.0, Theme.accent)
        }
        val caption = renderer.fitText(caption(), measuredWidth - 8.0)
        label(
            renderer,
            caption,
            maxOf(4.0, (measuredWidth - renderer.getStringWidth(caption)) / 2),
            (measuredHeight - renderer.fontHeight) / 2,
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
    init {
        onClick = {
            checked = !checked
            onCheckedChange(checked)
        }
    }

    override fun draw(renderer: GuiRenderer) {
        val trackWidth = 26.0
        val trackX = measuredWidth - trackWidth - 2.0
        val trackY = (measuredHeight - 12.0) / 2.0
        if (focused || hovered) {
            rectangle(renderer, trackX - 2, trackY - 2, trackWidth + 4, 16.0, Theme.muted)
        }
        val track =
            when {
                !effectiveEnabled -> Theme.disabled
                checked -> Theme.accent
                else -> Theme.disabled
            }
        rectangle(renderer, trackX, trackY, trackWidth, 12.0, track)
        rectangle(
            renderer,
            trackX + if (checked) 16.0 else 2.0,
            trackY + 2,
            8.0,
            8.0,
            when {
                !effectiveEnabled -> Theme.muted
                checked -> Theme.background
                else -> Theme.text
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
        (if (text.isEmpty()) 30.0 else renderer.getStringWidth(text) + 38.0) to 20.0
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
    }

    override fun intrinsicSize(renderer: GuiRenderer) = 140.0 to 24.0

    override fun draw(renderer: GuiRenderer) {
        rectangle(
            renderer,
            0.0,
            0.0,
            measuredWidth,
            measuredHeight,
            if (focused) Theme.hover else Theme.control,
        )
        val ratio =
            if (range.start == range.endInclusive) 0.0
            else (value - range.start) / (range.endInclusive - range.start)
        rectangle(
            renderer,
            3.0,
            measuredHeight - 6,
            (measuredWidth - 6).coerceAtLeast(0.0) * ratio,
            3.0,
            Theme.accent,
        )
        label(renderer, String.format(java.util.Locale.ROOT, "%.2f", value), 6.0, 4.0)
    }

    private fun change(next: Double) {
        val previous = value
        value = next
        if (value != previous) onValueChange(value)
    }

    private fun at(x: Double) {
        val ratio = if (right == left) 0.0 else ((x - left) / (right - left)).coerceIn(0.0, 1.0)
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
                KeyMapping.KEY_A -> -1
                KeyMapping.KEY_EQUALS,
                KeyMapping.KEY_D -> 1
                else -> return false
            }
        change(value + direction * (range.endInclusive - range.start) / 100)
        return true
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

    override fun caption() = label(value)

    override fun intrinsicSize(renderer: GuiRenderer) =
        maxOf(90.0, (options.maxOfOrNull { renderer.getStringWidth(label(it)) } ?: 0) + 24.0) to
            24.0
}

class TextField(
    var value: String = "",
    var placeholder: String = "",
    var onValueChange: (String) -> Unit = {},
) : Element() {
    var maxLength = 256
    var onSubmit: () -> Unit = {}

    init {
        focusable = true
    }

    override fun intrinsicSize(renderer: GuiRenderer) = 160.0 to 24.0

    override fun draw(renderer: GuiRenderer) {
        rectangle(renderer, 0.0, 0.0, measuredWidth, measuredHeight, background ?: Theme.control)
        if (focused) rectangle(renderer, 0.0, measuredHeight - 1, measuredWidth, 1.0, Theme.accent)
        var display =
            if (value.isEmpty() && !focused) placeholder else value + if (focused) "|" else ""
        while (
            display.isNotEmpty() && renderer.getStringWidth(display) > measuredWidth - 12
        ) display = display.drop(1)
        label(
            renderer,
            display,
            6.0,
            (measuredHeight - renderer.fontHeight) / 2,
            if (value.isEmpty()) Theme.muted else Theme.text,
        )
    }

    override fun pointerDown(button: Int, x: Double, y: Double) = button == 0

    override fun keyTyped(key: KeyMapping?, char: Char, repeat: Boolean): Boolean {
        val next =
            when {
                key == KeyMapping.KEY_TAB || key == KeyMapping.KEY_ESCAPE -> return false
                key == KeyMapping.KEY_ENTER -> {
                    onSubmit()
                    return true
                }
                key == KeyMapping.KEY_BACKSPACE -> value.dropLast(1)
                !char.isISOControl() && char != '\u0000' && value.length < maxLength -> value + char
                else -> return false
            }
        if (next != value) {
            value = next
            onValueChange(value)
        }
        return true
    }
}

class KeyField(
    var value: InputCodes.InputMapping? = null,
    var onValueChange: (InputCodes.InputMapping?) -> Unit = {},
) : Button() {
    var listening = false
        private set

    init {
        onClick = { listening = true }
    }

    override fun caption() = if (listening) "Press a key..." else value?.displayName ?: "Unbound"

    override fun intrinsicSize(renderer: GuiRenderer) = 160.0 to 24.0

    override fun focusChanged(focused: Boolean) {
        if (!focused) listening = false
    }

    override fun cancelInput() {
        super.cancelInput()
        listening = false
    }

    override fun keyTyped(key: KeyMapping?, char: Char, repeat: Boolean): Boolean {
        if (!listening) return super.keyTyped(key, char, repeat)
        if (repeat || key == null) return true
        if (key == KeyMapping.KEY_ESCAPE) {
            listening = false
            return true
        }
        val next = if (key == KeyMapping.KEY_BACKSPACE) null else key
        listening = false
        if (next != value) {
            value = next
            onValueChange(next)
        }
        return true
    }
}

/** Four compact RGBA channel tracks. Drag horizontally in a track to edit that channel. */
class ColorField(var value: Color = Color.WHITE, var onValueChange: (Color) -> Unit = {}) :
    Element() {
    private var channel = 0

    init {
        focusable = true
    }

    override fun intrinsicSize(renderer: GuiRenderer) = 160.0 to 48.0

    override fun draw(renderer: GuiRenderer) {
        rectangle(renderer, 0.0, 0.0, measuredWidth, measuredHeight, Theme.surface)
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
