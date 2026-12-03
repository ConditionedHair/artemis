package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** Filled sector whose drawing radius follows the horizontal scale. */
open class ArcElement(
    name: String,
    x: Double,
    y: Double,
    private val radius: Double,
    private val startAngle: Int,
    private val endAngle: Int,
    color: Color,
) : DrawableElement(name, x, y, 1.0, 1.0, color) {
    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        val scaledRadius = radius * xScale
        ScreenController.renderer.drawArc(
            left + scaledRadius,
            top + scaledRadius,
            scaledRadius,
            startAngle,
            endAngle,
            color,
        )
    }

    override val width: Double
        get() = radius * 2.0

    override val height: Double
        get() = radius * 2.0
}
