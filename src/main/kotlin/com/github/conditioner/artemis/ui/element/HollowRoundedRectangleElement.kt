package com.github.conditioner.artemis.ui.element

import java.awt.Color

/** Rounded border assembled from straight edges and hollow quarter-circle corners. */
open class HollowRoundedRectangleElement(
    name: String,
    x: Double,
    y: Double,
    width: Double,
    height: Double,
    radius: Double,
    thickness: Double,
    color: Color,
) :
    ElementGroup(
        name,
        x,
        y,
        1.0,
        1.0,
        color,
        RectangleElement("rect1", radius, 0.0, width - radius * 2.0, thickness, Color.WHITE),
        RectangleElement("rect1", radius, height, width - radius * 2.0, thickness, Color.WHITE),
        RectangleElement("rect2", 0.0, radius, thickness, height - radius * 2.0, Color.WHITE),
        RectangleElement("rect2", width, radius, thickness, height - radius * 2.0, Color.WHITE),
        HollowArcElement("arc1", 0.0, 0.15, radius, 0, 90, thickness * 0.8, Color.WHITE),
        HollowArcElement(
            "arc2",
            width - radius * 2.0,
            0.15,
            radius,
            270,
            360,
            thickness * 0.8,
            Color.WHITE,
        ),
        HollowArcElement(
            "arc3",
            0.0,
            height - radius * 2.0,
            radius,
            90,
            180,
            thickness * 0.8,
            Color.WHITE,
        ),
        HollowArcElement(
            "arc4",
            width - radius * 2.0,
            height - radius * 2.0,
            radius,
            180,
            270,
            thickness * 0.8,
            Color.WHITE,
        ),
    )
