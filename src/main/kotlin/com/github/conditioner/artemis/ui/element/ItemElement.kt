package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** Draws a version-owned item stack in a scaled 16-by-16 slot. */
open class ItemElement(
    name: String,
    x: Double,
    y: Double,
    private val itemStack: Any?,
    private val decorations: Boolean,
    private val countOverride: String?,
) : DrawableElement(name, x, y, 1.0, 1.0, Color.WHITE) {
    constructor(
        name: String,
        x: Double,
        y: Double,
        itemStack: Any?,
    ) : this(name, x, y, itemStack, false, null)

    constructor(
        name: String,
        x: Double,
        y: Double,
        itemStack: Any?,
        decorations: Boolean,
    ) : this(name, x, y, itemStack, decorations, null)

    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        ScreenController.renderer.drawItem(
            itemStack,
            left,
            top,
            xScale,
            yScale,
            decorations,
            countOverride,
        )
    }

    override val width: Double
        get() = 16.0 * xScale

    override val height: Double
        get() = 16.0 * yScale
}
