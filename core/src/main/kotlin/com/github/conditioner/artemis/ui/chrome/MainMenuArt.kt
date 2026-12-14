package com.github.conditioner.artemis.ui.chrome

import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color
import kotlin.math.ceil
import kotlin.math.hypot

/** Bow/trajectory composition, rather than a reskin of Minecraft's centred button stack. */
object MainMenuArt {
	fun draw(renderer: GuiRenderer, layout: NativeMenuLayout.Layout, width: Int, height: Int, versionLabel: String, drawMark: (Double, Double, Double) -> Unit) {
		val scale = layout.scale
		val left = layout.center - 300 * scale
		val top = layout.top
		fun rect(x: Double, y: Double, w: Double, h: Double, color: Color) =
			renderer.drawRectangle(left + x * scale, top + y * scale, w * scale, h * scale, color)
		fun text(value: String, x: Double, y: Double, size: Double, color: Color) =
			renderer.drawString(value, left + x * scale, top + y * scale, size * scale, size * scale, color)
		fun trail(x1: Double, y1: Double, x2: Double, y2: Double, color: Color) {
			val steps = ceil(hypot(x2 - x1, y2 - y1) / 5).toInt().coerceAtLeast(1)
			for (step in 0..steps) {
				val t = step.toDouble() / steps
				rect(x1 + (x2 - x1) * t, y1 + (y2 - y1) * t, 1.2, 1.2, color)
			}
		}
		renderer.drawGradientRectangle(0.0, 0.0, width.toDouble(), height.toDouble(), Color(25, 26, 30), Theme.background)
		// A restrained survey grid and angular flight path are drawn behind the hero mark.
		for (x in 32..568 step 32) rect(x.toDouble(), 40.0, 0.6, 218.0, Color(175, 169, 236, 7))
		for (y in 40..258 step 32) rect(32.0, y.toDouble(), 536.0, 0.6, Color(175, 169, 236, 7))
		val trajectory = Color(175, 169, 236, 65)
		trail(38.0, 152.0, 145.0, 45.0, trajectory)
		trail(145.0, 45.0, 252.0, 152.0, trajectory)
		trail(252.0, 152.0, 145.0, 259.0, trajectory)
		trail(145.0, 259.0, 38.0, 152.0, trajectory)
		for ((x, y) in listOf(38.0 to 152.0, 145.0 to 45.0, 252.0 to 152.0)) {
			rect(x - 3, y - 0.5, 6.0, 1.0, Theme.accent)
			rect(x - 0.5, y - 3, 1.0, 6.0, Theme.accent)
		}
		// Header rail and a long, broken arrow spine tie the illustration to the play panel.
		text("ARTEMIS / CLIENT", 32.0, 10.0, 0.72, Theme.text)
		text(versionLabel, 438.0, 10.0, 0.66, Theme.muted)
		rect(32.0, 30.0, 536.0, 0.8, Theme.border)
		rect(32.0, 30.0, 38.0, 1.2, Theme.accent)
		for (x in 14..300 step 14) rect(x.toDouble(), 152.0, 7.0, 0.7, Color(175, 169, 236, 80))
		drawMark(left + 76 * scale, top + 83 * scale, 138 * scale)
		text("ARTEMIS", 44.0, 224.0, 2.55, Theme.text)
		val panelX = left + 320 * scale
		val panelY = top + 78 * scale + layout.warningHeight
		val extraRows = (layout.primaryCount - 3).coerceAtLeast(0) * 44.0
		renderer.drawRoundedRectangle(panelX, panelY, 260 * scale, (148 + extraRows) * scale, 8 * scale, Theme.border)
		renderer.drawRoundedRectangle(panelX + 0.7 * scale, panelY + 0.7 * scale, 258.6 * scale, (146.6 + extraRows) * scale, 7.3 * scale, Color(25, 26, 29))
	}
}
