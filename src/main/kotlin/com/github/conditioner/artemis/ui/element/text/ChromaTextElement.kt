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

    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        allChildren.clear()
        directChildren.clear()
        var offsetX = 0.0
        for (index in text.indices) {
            val glyph = text[index].toString()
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
