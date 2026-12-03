package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** Solid rectangle whose dimensions compose with inherited scale. */
open class RectangleElement(
    name: String,
    x: Double,
    y: Double,
    width: Double,
    height: Double,
    xScale: Double,
    yScale: Double,
    color: Color,
) : DrawableElement(name, x, y, xScale, yScale, color) {
    protected val localWidth: Double = width
    protected val localHeight: Double = height

    constructor(
        name: String,
        x: Double,
        y: Double,
        width: Double,
        height: Double,
        color: Color,
    ) : this(name, x, y, width, height, 1.0, 1.0, color)

    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        ScreenController.renderer.drawRectangle(
            left,
            top,
            localWidth * xScale,
            localHeight * yScale,
            color,
        )
    }

    override val width: Double
        get() = localWidth * xScale

    override val height: Double
        get() = localHeight * yScale
}
