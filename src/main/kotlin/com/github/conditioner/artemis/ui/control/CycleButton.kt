package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.StatefulElement
import com.github.conditioner.artemis.util.TextFilters
import java.awt.Color

/** Digits in child names select slides; other children always draw. */
open class CycleButton(
    name: String,
    x: Double,
    y: Double,
    xScale: Double,
    yScale: Double,
    color: Color,
    private val slideCount: Int,
    vararg children: DrawableElement,
) : ElementGroup(name, x, y, xScale, yScale, color, *children), InputControl<Int>, StatefulElement {
    override var value: Int = 0

    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        for (child in directChildren) {
            val childName = child.name!!
            val localName = childName.substring(childName.lastIndexOf('.') + 1)
            val slideNumber = TextFilters.retainCharacters(localName, "1234567890")
            if (slideNumber.isEmpty() || slideNumber.toInt() == value) child.render()
        }
    }

    override fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) {
        if (isHovered(mouseX, mouseY)) {
            value++
            if (value == slideCount) value = 0
        }
    }

    @JvmSuppressWildcards
    override fun restoreState(state: List<Any?>): CycleButton {
        value = state[0] as Int
        return this
    }

    override fun captureState(): MutableList<Any?> = arrayListOf(value)
}
