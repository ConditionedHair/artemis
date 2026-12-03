package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.StatefulElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** Editable text with a placeholder and a left-trimmed visible suffix. */
open class TextField(
    name: String,
    x: Double,
    y: Double,
    xScale: Double,
    yScale: Double,
    color: Color,
    private val defaultText: String,
    vararg children: DrawableElement,
) :
    ElementGroup(name, x, y, xScale, yScale, color, *children),
    InputControl<String>,
    StatefulElement {
    private var text: String = defaultText
    private var isSelected: Boolean = false

    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        for (child in directChildren) {
            if (child.localName == "text" && child is TextElement) {
                val inset = child.left - this.left
                val availableWidth = width - 2.0 * inset
                var visibleText = text
                while (ScreenController.renderer.getStringWidth(visibleText) > availableWidth) {
                    visibleText = visibleText.substring(1)
                }
                child.text = visibleText
            }
        }
        super.render(left, top, xScale, yScale, color)
    }

    override fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) {
        isSelected = isHovered(mouseX, mouseY)
        if (text == defaultText && isSelected) text = ""
        else if (text.isEmpty() && !isSelected) text = defaultText
    }

    override fun keyTyped(key: InputCodes.KeyMapping?, character: Char, repeatEvent: Boolean) {
        if (isSelected) {
            if (key == InputCodes.KeyMapping.KEY_BACKSPACE) {
                if (text.isNotEmpty()) text = text.substring(0, text.length - 1)
            } else {
                text += character
            }
        }
    }

    override var value: String
        get() = if (text == defaultText) "" else text
        set(value) {
            text = value
        }

    @JvmSuppressWildcards
    override fun restoreState(state: List<Any?>): TextField {
        text = state[0] as String
        isSelected = state[1] as Boolean
        return this
    }

    override fun captureState(): MutableList<Any?> = arrayListOf(text, isSelected)
}
