package com.github.conditioner.artemis.ui.element.text

import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** A text run measured and drawn by the installed GUI renderer. */
open class TextElement(
    name: String,
    override var text: String,
    x: Double,
    y: Double,
    xScale: Double,
    yScale: Double,
    color: Color,
) : DrawableElement(name, x, y, xScale, yScale, color), TextContent {
    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        ScreenController.renderer.drawString(text, left, top, xScale, yScale, color)
    }

    override val width: Double
        get() = ScreenController.renderer.getStringWidth(text) * xScale

    override val height: Double
        get() = ScreenController.renderer.fontHeight * yScale
}
