package com.github.conditioner.artemis.ui.element

import java.awt.Color

/** Rectangular border assembled from four solid edges. */
open class HollowRectangleElement(
    name: String,
    x: Double,
    y: Double,
    width: Double,
    height: Double,
    thickness: Double,
    color: Color,
) : ElementGroup(name, x, y, 1.0, 1.0, color) {
    constructor(
        name: String,
        x: Double,
        y: Double,
        width: Double,
        height: Double,
        color: Color,
    ) : this(name, x, y, width, height, 1.0, color)

    init {
        addChildren(
            RectangleElement("top", 0.0, 0.0, width, thickness, Color.WHITE),
            RectangleElement("bottom", 0.0, height - thickness, width, thickness, Color.WHITE),
            RectangleElement(
                "left",
                0.0,
                thickness,
                thickness,
                height - thickness * 2.0,
                Color.WHITE,
            ),
            RectangleElement(
                "right",
                width - thickness,
                thickness,
                thickness,
                height - thickness * 2.0,
                Color.WHITE,
            ),
        )
    }
}
