package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.minecraft189.ui.NativeMainMenuArt
import com.github.conditioner.artemis.platform.minecraft189.ui.NativeMenuLayout
import com.github.conditioner.artemis.platform.minecraft189.ui.NativeMenuUtilityIcon
import com.github.conditioner.artemis.platform.minecraft189.ui.NativeMenuUtilityIcons
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class NativeMainMenuArtTest {
	@Test
	fun drawsDistinctHeroAndPlayRegionsWithoutPaintingOutsideTheViewport() {
		for ((width, height) in listOf(64 to 48, 160 to 120, 320 to 240, 427 to 240, 960 to 540)) {
			val renderer = RecordingRenderer(width, height)
			val layout = NativeMenuLayout.arrange(width, height, listOf(1, 2, 14, 0, 4, 5))
			var markCount = 0
			NativeMainMenuArt.draw(renderer, layout, width, height) { x, y, size ->
				markCount++
				assertTrue(x >= 0 && y >= 0 && size > 0)
				assertTrue(x + size < layout.center)
				assertTrue(y + size <= height)
			}
			assertEquals(1, markCount)
			assertEquals(listOf("ARTEMIS / CLIENT", "MINECRAFT 1.8.9", "ARTEMIS"), renderer.labels)
			assertTrue(renderer.surfaces > 100) // Grid and angular trajectory, not a flat logo stack.
		}
	}

	@Test
	fun utilityIconsHaveNativeActionIdsAndNoPermanentCaptions() {
		assertEquals(listOf(0, 5, 4), NativeMenuUtilityIcon.entries.map { it.buttonId })
		assertNull(NativeMenuUtilityIcon.forButton(1))
		for (icon in NativeMenuUtilityIcon.entries) {
			val renderer = RecordingRenderer(100, 100)
			NativeMenuUtilityIcons.draw(renderer, icon, 10, 10, 24, 24, true, false)
			assertTrue(renderer.surfaces > 0)
			assertTrue(renderer.labels.all(String::isEmpty))
		}
	}

	private class RecordingRenderer(private val width: Int, private val height: Int) : GuiRenderer() {
		val labels = mutableListOf<String>()
		var surfaces = 0
		override val fontHeight = 12
		override fun getStringWidth(text: String) = text.length * 6
		override fun drawString(text: String, x: Double, y: Double, scaleX: Double, scaleY: Double, color: Color) {
			labels += text
			assertTrue(x >= 0 && y >= 0 && x < width && y < height)
		}
		override fun drawRectangle(x: Double, y: Double, width: Double, height: Double, color: Color) {
			surfaces++
			assertTrue("Surface outside viewport", x >= 0 && y >= 0 && width >= 0 && height >= 0 && x + width <= this.width + 0.01 && y + height <= this.height + 0.01)
		}
		override fun drawGradientRectangle(x: Double, y: Double, width: Double, height: Double, top: Color, bottom: Color) = drawRectangle(x, y, width, height, top)
		override fun enableScissor(x: Double, y: Double, width: Double, height: Double) {}
		override fun disableScissor() {}
		override fun drawImage(image: Any?, x: Double, y: Double, width: Double, height: Double, u: Double, v: Double, regionWidth: Double, regionHeight: Double, textureWidth: Double, textureHeight: Double) {}
		override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double) {}
		override fun drawArc(x: Double, y: Double, radius: Double, start: Int, end: Int, color: Color) {}
		override fun drawHollowArc(x: Double, y: Double, radius: Double, start: Int, end: Int, thickness: Double, color: Color) {}
	}
}
