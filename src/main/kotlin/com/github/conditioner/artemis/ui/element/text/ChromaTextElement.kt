package com.github.conditioner.artemis.ui.element.text

import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color

/** Rebuilds glyph elements with a position-dependent colour cycle. */
open class ChromaTextElement(
    name: String,
    override val text: String,
    x: Double,
    y: Double,
    xScale: Double,
    yScale: Double,
    alpha: Int,
    private val cycleTime: Int,
) : ElementGroup(name, x, y, xScale, yScale, Color.WHITE), TextContent {
    private val transparency: Int = alpha

    override val width: Double
        get() = ScreenController.renderer.getStringWidth(text) * xScale

    override val height: Double
        get() = ScreenController.renderer.fontHeight * yScale

    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        allChildren.clear()
        directChildren.clear()
        var offsetX = 0.0
        var formatting = ""
        var index = 0
        while (index < text.length) {
            if (text[index] == '§' && index + 1 < text.length) {
                val code = text[index + 1].lowercaseChar()
                // Colour codes reset formatting, but chroma still owns the glyph colour.
                if (code in "0123456789abcdefr") formatting = ""
                else if (code in "klmno") formatting += "§$code"
                index += 2
                continue
            }
            val glyph = formatting + text[index]
            addChild(
                TextElement(
                    "letter$index",
                    glyph,
                    offsetX,
                    0.0,
                    1.0,
                    1.0,
                    getChroma(this.left + offsetX, this.top, transparency, cycleTime),
                )
            )
            offsetX += ScreenController.renderer.getStringWidth(glyph)
            index++
        }
        super.render(left, top, xScale, yScale, color)
    }

    open fun getChroma(x: Double, y: Double, alpha: Int, cycleTime: Int): Color {
        val phase = (System.currentTimeMillis() - (x * 10.0 - y * 10.0)).toLong()
        val chroma = Color(Color.HSBtoRGB((phase % cycleTime).toFloat() / cycleTime, 0.8f, 0.8f))
        return Color(chroma.red, chroma.green, chroma.blue, alpha)
    }

    companion object {
        @JvmStatic
        fun fromTextElement(textElement: TextElement, cycleTime: Int): ChromaTextElement =
            ChromaTextElement(
                textElement.localName,
                textElement.text,
                textElement.localX,
                textElement.localY,
                textElement.localScaleX,
                textElement.localScaleY,
                textElement.localColor.alpha,
                cycleTime,
            )
    }
}
