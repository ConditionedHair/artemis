package com.github.conditioner.artemis.mod.impl.inventory

import com.github.conditioner.artemis.ui.element.ContainerBackgroundElement
import com.github.conditioner.artemis.ui.element.ItemElement
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class InventoryRenderingTest {
	@Test fun resourcePackContainerUsesThreeScaledStripsWithoutPlayerInventory() {
		val renderer = RecordingRenderer()
		ScreenController.renderer = renderer
		val texture = Any()
		for (titled in listOf(false, true)) {
			renderer.strips.clear()
			ContainerBackgroundElement(texture, titled).render(10.0, 20.0, 2.0, 3.0, Color.WHITE)
			val header = if (titled) 17.0 else 7.0
			assertEquals(listOf(
				Strip(texture, 10.0, 20.0, 352.0, header * 3, 0.0, header),
				Strip(texture, 10.0, 20.0 + header * 3, 352.0, 162.0, 17.0, 54.0),
				Strip(texture, 10.0, 20.0 + (header + 54) * 3, 352.0, 21.0, 215.0, 7.0),
			), renderer.strips)
		}
	}

	@Test fun itemDecorationsAndScaleReachRendererUnchanged() {
		val renderer = RecordingRenderer()
		ScreenController.renderer = renderer
		val stack = Any()
		for (decorations in listOf(false, true)) {
			ItemElement("item", 0.0, 0.0, stack, decorations).render(13.0, 29.0, 2.0, 3.0, Color.WHITE)
			assertSame(stack, renderer.item)
			assertEquals(decorations, renderer.decorations)
			assertEquals(listOf(13.0, 29.0, 2.0, 3.0), renderer.itemGeometry)
		}
	}

	private data class Strip(val texture: Any?, val x: Double, val y: Double, val width: Double, val height: Double, val v: Double, val regionHeight: Double)

	private class RecordingRenderer : GuiRenderer() {
		val strips = mutableListOf<Strip>()
		var item: Any? = null
		var decorations = false
		var itemGeometry = emptyList<Double>()
		override val fontHeight = 9
		override fun getStringWidth(text: String) = text.length * 6
		override fun drawImage(image: Any?, x: Double, y: Double, width: Double, height: Double, u: Double, v: Double, regionWidth: Double, regionHeight: Double, textureWidth: Double, textureHeight: Double) {
			assertEquals(0.0, u, 0.0)
			assertEquals(176.0, regionWidth, 0.0)
			assertEquals(256.0, textureWidth, 0.0)
			assertEquals(256.0, textureHeight, 0.0)
			strips += Strip(image, x, y, width, height, v, regionHeight)
		}
		override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double, decorations: Boolean, countOverride: String?) {
			this.item = item
			this.decorations = decorations
			itemGeometry = listOf(x, y, scaleX, scaleY)
		}
		override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double) {}
		override fun drawString(text: String, x: Double, y: Double, scaleX: Double, scaleY: Double, color: Color) {}
		override fun enableScissor(x: Double, y: Double, width: Double, height: Double) {}
		override fun disableScissor() {}
		override fun drawRectangle(x: Double, y: Double, width: Double, height: Double, color: Color) {}
		override fun drawGradientRectangle(x: Double, y: Double, width: Double, height: Double, top: Color, bottom: Color) {}
		override fun drawArc(x: Double, y: Double, radius: Double, start: Int, end: Int, color: Color) {}
		override fun drawHollowArc(x: Double, y: Double, radius: Double, start: Int, end: Int, thickness: Double, color: Color) {}
	}
}
