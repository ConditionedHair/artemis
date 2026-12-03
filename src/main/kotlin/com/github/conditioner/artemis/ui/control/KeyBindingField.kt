package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.StatefulElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** Captures the next mapped key after a click and centres its label. */
open class KeyBindingField(
    name: String,
    x: Double,
    y: Double,
    xScale: Double,
    yScale: Double,
    color: Color,
    vararg children: DrawableElement,
) :
    ElementGroup(name, x, y, xScale, yScale, color, *children),
    InputControl<InputCodes.InputMapping?>,
    StatefulElement {
    private var key: InputCodes.InputMapping? = null
    private var selected: Boolean = false
    private var overrideSet: Boolean = false

    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        for (child in directChildren) {
            val currentKey = key
            if (child.name!!.contains("keyinput") && currentKey != null) {
                val label = currentKey.displayName.split("_")[1]
                (child as TextElement).text = label
                // Integer font-width division is intentional.
                child.localX = width / 2.0 - ScreenController.renderer.getStringWidth(label) / 2
            }
        }
        super.render(left, top, xScale, yScale, color)
    }

    @JvmSuppressWildcards
    override fun restoreState(state: List<Any?>): KeyBindingField {
        if (!overrideSet) {
            key = state[0] as InputCodes.InputMapping?
            selected = state[1] as Boolean
        } else {
            overrideSet = false
        }
        return this
    }

    override fun captureState(): MutableList<Any?> = arrayListOf(key, selected)

    override var value: InputCodes.InputMapping?
        get() = key
        set(value) {
            key = value
            overrideSet = true
        }

    override fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) {
        selected = isHovered(mouseX, mouseY)
    }

    override fun keyTyped(key: InputCodes.KeyMapping?, character: Char, repeatEvent: Boolean) {
        if (selected) {
            this.key = key
            selected = false
        }
    }
}
