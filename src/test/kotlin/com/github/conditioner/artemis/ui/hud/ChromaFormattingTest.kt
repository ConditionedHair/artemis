package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.mod.ModSettings
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class ChromaFormattingTest {
    @Test
    fun chromaPreservesNameAndDurationFormattingWithoutDrawingControlCharacters() {
        val renderer = RecordingRenderer()
        ScreenController.renderer = renderer
        for (style in listOf("name", "duration")) for (format in
            listOf("§l", "§o", "§n", "§l§o§n")) {
            renderer.texts.clear()
            renderer.positions.clear()
            val settings = ModSettings(mapOf(style + "alpha" to 255, style + "chroma" to true))
            val text =
                HudElements.text(settings, style, format + "Ab", 2.0, 3.0, style) as DrawableElement
            val expectedWidth = renderer.getStringWidth(format + "Ab").toDouble()
            assertEquals(expectedWidth, text.width, 0.0)
            text.update(null, null, "root")
            text.render()
            assertEquals(listOf(format + "A", format + "b"), renderer.texts)
            assertEquals(
                listOf(2.0, 2.0 + renderer.getStringWidth(format + "A")),
                renderer.positions,
            )
            assertEquals(expectedWidth, text.width, 0.0)
        }
    }

    @Test
    fun resetsAndColourCodesClearFormattingButKeepChroma() {
        val renderer = RecordingRenderer()
        ScreenController.renderer = renderer
        val settings = ModSettings(mapOf("namealpha" to 255, "namechroma" to true))
        val text =
            HudElements.text(settings, "name", "§lA§rB§oC§aD", 0.0, 0.0, "name") as DrawableElement
        text.render()
        assertEquals(listOf("§lA", "B", "§oC", "D"), renderer.texts)
    }

    private class RecordingRenderer : GuiRenderer() {
        val texts = mutableListOf<String>()
        val positions = mutableListOf<Double>()
        override val fontHeight = 9

        override fun getStringWidth(text: String): Int {
            var width = 0
            var bold = false
            var index = 0
            while (index < text.length) {
                if (text[index] == '§' && index + 1 < text.length) {
                    val code = text[index + 1].lowercaseChar()
                    if (code == 'l') bold = true
                    if (code in "0123456789abcdefr") bold = false
                    index += 2
                } else {
                    width += if (bold) 7 else 6
                    index++
                }
            }
            return width
        }

        override fun drawString(
            text: String,
            x: Double,
            y: Double,
            scaleX: Double,
            scaleY: Double,
            color: Color,
        ) {
            texts += text
            positions += x
        }

        override fun enableScissor(x: Double, y: Double, width: Double, height: Double) {}

        override fun disableScissor() {}

        override fun drawRectangle(
            x: Double,
            y: Double,
            width: Double,
            height: Double,
            color: Color,
        ) {}

        override fun drawGradientRectangle(
            x: Double,
            y: Double,
            width: Double,
            height: Double,
            top: Color,
            bottom: Color,
        ) {}

        override fun drawImage(
            image: Any?,
            x: Double,
            y: Double,
            width: Double,
            height: Double,
            u: Double,
            v: Double,
            regionWidth: Double,
            regionHeight: Double,
            textureWidth: Double,
            textureHeight: Double,
        ) {}

        override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double) {}

        override fun drawArc(
            x: Double,
            y: Double,
            radius: Double,
            start: Int,
            end: Int,
            color: Color,
        ) {}

        override fun drawHollowArc(
            x: Double,
            y: Double,
            radius: Double,
            start: Int,
            end: Int,
            thickness: Double,
            color: Color,
        ) {}
    }
}
