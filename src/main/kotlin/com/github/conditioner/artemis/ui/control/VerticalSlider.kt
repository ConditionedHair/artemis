package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.StatefulElement
import java.awt.Color

/** Children named with "slider" follow the selected vertical value. */
open class VerticalSlider(
    name: String,
    x: Double,
    y: Double,
    xScale: Double,
    yScale: Double,
    color: Color,
    vararg children: DrawableElement,
) :
    ElementGroup(name, x, y, xScale, yScale, color, *children),
    InputControl<Double>,
    StatefulElement {
    private var selected: Boolean = false
    override var value: Double = 0.0

    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        val slideGroup = ElementGroup("slideGroup", 0.0, height * value, 1.0, 1.0, Color.WHITE)
        addChild(slideGroup)
        for (child in directChildren) {
            if (child.name!!.contains("slider")) {
                slideGroup.addChild(child)
                child.update(screen, slideGroup, slideGroup.name)
            }
        }
        super.render(left, top, xScale, yScale, color)
    }

    override fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) {
        selected = isHovered(mouseX, mouseY)
        update(mouseY)
    }

    override fun mouseDragged(button: Int, mouseX: Double, mouseY: Double) {
        update(mouseY)
    }

    open fun update(mouseY: Double) {
        if (selected) {
            value = (minOf(bottom - 1.0, maxOf(top + 1.0, mouseY)) - top) / height
        }
    }

    @JvmSuppressWildcards
    override fun restoreState(state: List<Any?>): VerticalSlider {
        selected = state[0] as Boolean
        value = state[1] as Double
        return this
    }

    override fun captureState(): MutableList<Any?> = arrayListOf(selected, value)
}
