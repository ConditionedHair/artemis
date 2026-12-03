package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** Resource-pack hotbar background with one to five 20-pixel slots and a one-pixel border. */
open class HotbarElement(
    name: String,
    x: Double,
    y: Double,
    private val slots: Int,
    private val vertical: Boolean = false,
) : DrawableElement(name, x, y, 1.0, 1.0, Color.WHITE) {
    init {
        require(slots in 1..5) { "Hotbar slots must be between 1 and 5" }
    }

    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        ScreenController.renderer.drawHotbar(left, top, slots, vertical, xScale, yScale)
    }

    override val width: Double
        get() = (if (vertical) 22.0 else slots * 20.0 + 2.0) * xScale

    override val height: Double
        get() = (if (vertical) slots * 20.0 + 2.0 else 22.0) * yScale
}
