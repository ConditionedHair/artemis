package com.github.conditioner.artemis.mod.impl.mousestrokes

import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.UiIcon
import com.github.conditioner.artemis.ui.screen.ScreenController
import java.awt.Color
import org.junit.Assert.*
import org.junit.Test

class MouseStrokesHudTest {
	@Test fun longestThinnestTrailHasWholeFrameGeometryBudget() {
		val points = List(192) { i -> MouseStrokesState.Point(if (i % 2 == 0) -1.0 else 1.0, if (i % 2 == 0) 1.0 else -1.0, i.toLong()) }
		val total = points.zipWithNext().sumOf { (a, b) ->
			MouseStrokesHud.trailSteps(a, b, 64.0, 0.08, points.size - 1)
		}
		assertTrue(total in 191..MouseStrokesHud.MAX_TRAIL_DISCS)
	}

	@Test fun previewRendersBothModesWithOwnIconAndStableSquareBounds() {
		val old = ScreenController.renderer
		val renderer = RecordingRenderer()
		ScreenController.renderer = renderer
		try {
			val hud = MouseStrokesHud()
			hud.showPreview = true
			assertEquals("Mouse Strokes", hud.displayName)
			assertEquals(UiIcon.MOUSE_STROKES, UiIcon.forModule(hud.id))
			assertEquals(48.0, hud.width, 0.0)
			assertEquals(hud.width, hud.height, 0.0)
			hud.settings["backgroundRadius"] = 0.0
			fun render(mode: Int): List<Circle> {
				renderer.circles.clear()
				hud.settings["mode"] = mode
				val group = ElementGroup("hud", 10.0, 20.0, 2.0, 2.0, Color.WHITE)
				hud.buildContent(group)
				group.update(null, null, "root")
				group.render()
				return renderer.circles.toList()
			}
			val dot = render(0)
			assertEquals(2, dot.size)
			assertEquals(58.0, dot.last().x, 0.0)
			assertEquals(68.0, dot.last().y, 0.0)
			val snake = render(1)
			assertTrue(snake.size > dot.size)
			assertTrue(snake.any { it.color.alpha in 1..254 })
			for (circle in dot + snake) {
				assertTrue(circle.x - circle.radius >= 10.0)
				assertTrue(circle.y - circle.radius >= 20.0)
				assertTrue(circle.x + circle.radius <= 106.0)
				assertTrue(circle.y + circle.radius <= 116.0)
			}
			hud.settings["middleDot"] = 0
			hud.settings["snakeHead"] = 0
			assertTrue(render(1).none { it.color == Color(255, 85, 85) || it.color == Color(85, 255, 255) })
		} finally {
			ScreenController.renderer = old
		}
	}

	private data class Circle(val x: Double, val y: Double, val radius: Double, val color: Color)
	private class RecordingRenderer : GuiRenderer() {
		val circles = mutableListOf<Circle>()
		override fun drawDiscs(discs: List<Disc>) {
			assertTrue(discs.size <= MouseStrokesHud.MAX_TRAIL_DISCS + 2)
			assertTrue(discs.all { it.color.alpha > 0 })
			super.drawDiscs(discs)
		}
		override val fontHeight = 9
		override fun getStringWidth(text: String) = text.length * 6
		override fun drawString(text: String, x: Double, y: Double, scaleX: Double, scaleY: Double, color: Color) {}
		override fun enableScissor(x: Double, y: Double, width: Double, height: Double) {}
		override fun disableScissor() {}
		override fun drawRectangle(x: Double, y: Double, width: Double, height: Double, color: Color) {}
		override fun drawGradientRectangle(x: Double, y: Double, width: Double, height: Double, top: Color, bottom: Color) {}
		override fun drawImage(image: Any?, x: Double, y: Double, width: Double, height: Double, u: Double, v: Double, regionWidth: Double, regionHeight: Double, textureWidth: Double, textureHeight: Double) {}
		override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double) {}
		override fun drawArc(x: Double, y: Double, radius: Double, start: Int, end: Int, color: Color) {
			circles += Circle(x, y, radius, color)
		}
		override fun drawHollowArc(x: Double, y: Double, radius: Double, start: Int, end: Int, thickness: Double, color: Color) {}
	}
}
