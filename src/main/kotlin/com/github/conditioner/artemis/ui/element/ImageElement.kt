package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.resource.ImageResources
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** Draws a texture region at scaled dimensions, without tinting. */
open class ImageElement(
    name: String,
    private val resourceLocation: String,
    x: Double,
    y: Double,
    width: Double,
    height: Double,
    private val textureX: Double,
    private val textureY: Double,
    private val textureWidth: Double,
    private val textureHeight: Double,
    private val fullTextureWidth: Double,
    private val fullTextureHeight: Double,
    color: Color,
) : RectangleElement(name, x, y, width, height, color) {
    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        ScreenController.renderer.drawImage(
            ImageResources.getResource(resourceLocation),
            left,
            top,
            localWidth * xScale,
            localHeight * yScale,
            textureX,
            textureY,
            textureWidth,
            textureHeight,
            fullTextureWidth,
            fullTextureHeight,
        )
    }
}
