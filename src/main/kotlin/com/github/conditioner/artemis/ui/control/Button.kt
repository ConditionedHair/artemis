package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import java.awt.Color

/** Notifies the owning screen when any button clicks inside this group. */
open class Button(
    name: String,
    x: Double,
    y: Double,
    xScale: Double,
    yScale: Double,
    color: Color,
    vararg children: DrawableElement,
) : ElementGroup(name, x, y, xScale, yScale, color, *children), InteractiveElement {
    override fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) {
        if (isHovered(mouseX, mouseY)) screen!!.buttonPressed(localName)
    }
}
