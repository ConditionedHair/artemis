package com.github.conditioner.artemis.ui.element

import java.awt.Color

/** Filled rectangle assembled from straight regions and quarter-circle corners. */
open class RoundedRectangleElement(
    name: String,
    x: Double,
    y: Double,
    width: Double,
    height: Double,
    radius: Double,
    color: Color,
) :
    ElementGroup(
        name,
        x,
        y,
        1.0,
        1.0,
        color,
        ArcElement("circle1", 0.0, 0.0, radius, 0, 90, Color.WHITE),
        ArcElement("circle2", width - radius * 2.0, 0.0, radius, 270, 360, Color.WHITE),
        ArcElement("circle3", 0.0, height - radius * 2.0, radius, 90, 180, Color.WHITE),
        ArcElement(
            "circle4",
            width - radius * 2.0,
            height - radius * 2.0,
            radius,
            180,
            270,
            Color.WHITE,
        ),
        RectangleElement("rect1", 0.0, radius, width, height - radius * 2.0, Color.WHITE),
        RectangleElement("rect2", radius, 0.0, width - radius * 2.0, radius, Color.WHITE),
        RectangleElement(
            "rect2",
            radius,
            height - radius,
            width - radius * 2.0,
            radius,
            Color.WHITE,
        ),
    )
