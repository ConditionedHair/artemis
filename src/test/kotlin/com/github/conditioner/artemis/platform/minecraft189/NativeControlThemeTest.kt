package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.minecraft189.ui.NativeControlTheme
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class NativeControlThemeTest {
	@Test
	fun thumbUsesNativeFourPixelInsetAndClampsOnlyThePaintedPosition() {
		for ((position, expected) in listOf(-1.0 to 14.0, 0.0 to 14.0, 0.5 to 85.0, 1.0 to 156.0, 2.0 to 156.0, Double.NaN to 14.0)) {
			val geometry = NativeControlTheme.geometry(10, 20, 150, 20, position)
			assertEquals(14.0, geometry.start, 0.0)
			assertEquals(156.0, geometry.end, 0.0)
			assertEquals(expected, geometry.thumb, 0.0)
		}
	}

	@Test
	fun paintsThemedTrackThumbAndCaptionWithDisabledWinningOverHover() {
		val renderer = RecordingRenderer()
		NativeControlTheme.drawSlider(renderer, "FOV: Normal", 10, 20, 150, 20, true, true, 0.5)
		assertEquals("FOV: Normal", renderer.caption)
		assertTrue(renderer.colors.containsAll(listOf(Theme.hover, Theme.accent, Theme.text)))
		assertTrue(renderer.rectangles.any { it[0] == 15.0 && it[2] == 69.0 }) // Filled half-track, minus its rounded end caps.
		assertTrue(renderer.rectangles.any { it[0] == 83.0 && it[2] == 4.0 }) // Thumb centred at x=85.
		assertTrue(renderer.captionBottom < 34.0) // Caption stays above the track/thumb.
		val disabled = RecordingRenderer()
		NativeControlTheme.drawSlider(disabled, "Music: OFF", 10, 20, 150, 20, false, true, 0.0)
		assertTrue(disabled.colors.containsAll(listOf(Theme.disabled, Theme.muted)))
		assertFalse(disabled.colors.contains(Theme.hover))
		assertFalse(disabled.colors.contains(Theme.accent))
	}

	private class RecordingRenderer : GuiRenderer() {
		val colors = mutableListOf<Color>()
		val rectangles = mutableListOf<List<Double>>()
		var caption = ""
		var captionBottom = 0.0
		override val fontHeight = 10
		override fun getStringWidth(text: String) = text.length * 6
		override fun drawString(text: String, x: Double, y: Double, scaleX: Double, scaleY: Double, color: Color) {
			caption = text
			captionBottom = y + fontHeight * scaleY
			colors += color
		}
		override fun drawRectangle(x: Double, y: Double, width: Double, height: Double, color: Color) {
			rectangles += listOf(x, y, width, height)
			colors += color
		}
		override fun drawArc(x: Double, y: Double, radius: Double, start: Int, end: Int, color: Color) { colors += color }
		override fun enableScissor(x: Double, y: Double, width: Double, height: Double) {}
		override fun disableScissor() {}
		override fun drawGradientRectangle(x: Double, y: Double, width: Double, height: Double, top: Color, bottom: Color) {}
		override fun drawImage(image: Any?, x: Double, y: Double, width: Double, height: Double, u: Double, v: Double, regionWidth: Double, regionHeight: Double, textureWidth: Double, textureHeight: Double) {}
		override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double) {}
		override fun drawHollowArc(x: Double, y: Double, radius: Double, start: Int, end: Int, thickness: Double, color: Color) {}
	}
}
