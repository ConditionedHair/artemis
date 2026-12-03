package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.input.InputState
import com.github.conditioner.artemis.resource.ImageResources
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.HollowRectangleElement
import com.github.conditioner.artemis.ui.element.ImageElement
import com.github.conditioner.artemis.ui.element.StatefulElement
import com.github.conditioner.artemis.util.Maths
import java.awt.Color

/** Retains the bundled palette's original sampling geometry. */
open class ColorPicker(
    name: String,
    x: Double,
    y: Double,
    width: Double,
    height: Double,
    xScale: Double,
    yScale: Double,
    image: String,
    textureWidth: Double,
    textureHeight: Double,
) :
    ElementGroup(
        name,
        x,
        y,
        xScale,
        yScale,
        Color.WHITE,
        ImageElement(
            "image",
            image,
            0.0,
            0.0,
            width,
            height,
            0.0,
            0.0,
            textureWidth,
            textureHeight,
            textureWidth,
            textureHeight,
            Color.WHITE,
        ),
    ),
    InputControl<Color>,
    StatefulElement {
    override var value: Color = Color.WHITE
    var isSelected: Boolean = false
        private set

    private var mouseX: Double = 0.0
    private var mouseY: Double = 0.0
    private var firstRun: Boolean = true

    override fun mouseClicked(button: Int, mouseX: Double, mouseY: Double) {
        isSelected = isHovered(mouseX, mouseY)
        updateColorFromPointer()
    }

    override fun mouseDragged(button: Int, mouseX: Double, mouseY: Double) {
        updateColorFromPointer()
    }

    private fun updateColorFromPointer() {
        if (isSelected) {
            // Sampling follows the live pointer, not the event's coordinates.
            val sampleX = Maths.clamp(InputState.mouseX, left, left + 49.0) - left
            val sampleY = Maths.clamp(InputState.mouseY, top, top + 49.0) - top
            value =
                Color(
                    ImageResources.getBufferedImage("colorPicker.png")!!.getRGB(
                        sampleX.toInt() * 12,
                        (sampleY * 7.76).toInt(),
                    )
                )
            mouseX = sampleX
            mouseY = sampleY
        }
        value = Color(value.red, value.green, value.blue)
    }

    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        val palette = ImageResources.getBufferedImage("colorPicker.png")!!
        if (firstRun) {
            var matched = false
            val targetColor = Color(value.red, value.green, value.blue).rgb
            var pixelX = 0
            while (pixelX < palette.width && !matched) {
                for (pixelY in 0 until palette.height) {
                    if (palette.getRGB(pixelX, pixelY) == targetColor) {
                        mouseX = pixelX / 12.0
                        mouseY = pixelY / 8.76 + 3.0
                        matched = true
                        break
                    }
                }
                pixelX++
            }
        }
        addChild(
            HollowRectangleElement("highlight", mouseX - 3.0, mouseY - 3.0, 6.0, 6.0, Color.WHITE)
        )
        super.render(left, top, xScale, yScale, color)
        firstRun = false
    }

    @JvmSuppressWildcards
    override fun restoreState(state: List<Any?>): ColorPicker {
        value = state[0] as Color
        isSelected = state[1] as Boolean
        firstRun = state[2] as Boolean
        mouseX = state[3] as Double
        mouseY = state[4] as Double
        return this
    }

    override fun captureState(): MutableList<Any?> =
        arrayListOf(value, isSelected, firstRun, mouseX, mouseY)
}
