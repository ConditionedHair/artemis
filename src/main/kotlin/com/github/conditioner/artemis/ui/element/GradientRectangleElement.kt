package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.util.ColorMath
import java.awt.Color

/** Vertical gradient tinted by the composed element colour. */
open class GradientRectangleElement(
    name: String,
    x: Double,
    y: Double,
    width: Double,
    height: Double,
    private val topColor: Color,
    private val bottomColor: Color,
) : RectangleElement(name, x, y, width, height, Color.WHITE) {
    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        ScreenController.renderer.drawGradientRectangle(
            left,
            top,
            localWidth * xScale,
            localHeight * yScale,
            ColorMath.multiply(topColor, color),
            ColorMath.multiply(bottomColor, color),
        )
    }
}
