package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.StatefulElement
import java.awt.Color

/** Children named with "slider" follow the selected horizontal value. */
open class HorizontalSlider(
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
    private var sliderValue: Double = 0.0
    private var overrideSet: Boolean = false

    override var value: Double
        get() = sliderValue
        set(value) {
            sliderValue = value
            overrideSet = true
        }

    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        val slideGroup = ElementGroup("slideGroup", width * value, 0.0, 1.0, 1.0, Color.WHITE)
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
        update(mouseX)
    }

    override fun mouseDragged(button: Int, mouseX: Double, mouseY: Double) {
        update(mouseX)
    }

    open fun update(mouseX: Double) {
        if (selected) {
            sliderValue = (minOf(right - 1.0, maxOf(left + 1.0, mouseX)) - left) / width
        }
    }

    @JvmSuppressWildcards
    override fun restoreState(state: List<Any?>): HorizontalSlider {
        if (!overrideSet) {
            selected = state[0] as Boolean
            sliderValue = state[1] as Double
        } else {
            overrideSet = false
        }
        return this
    }

    override fun captureState(): MutableList<Any?> = arrayListOf(selected, value)
}
