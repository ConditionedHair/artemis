package com.github.conditioner.artemis.ui.element.text

import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** Places runs side by side using their unscaled font widths. */
open class MultiTextElement(
    name: String,
    x: Double,
    y: Double,
    xScale: Double,
    yScale: Double,
    color: Color,
    vararg textElements: TextContent,
) : ElementGroup(name, x, y, xScale, yScale, color), TextContent {
    override val text: String = buildString {
        var offsetX = 0
        for (textElement in textElements) {
            addChild(
                ElementGroup(
                    "textGroup$offsetX",
                    offsetX.toDouble(),
                    0.0,
                    1.0,
                    1.0,
                    Color.WHITE,
                    textElement as DrawableElement,
                )
            )
            val segment = textElement.text
            append(segment)
            offsetX += ScreenController.renderer.getStringWidth(segment)
        }
    }
}
