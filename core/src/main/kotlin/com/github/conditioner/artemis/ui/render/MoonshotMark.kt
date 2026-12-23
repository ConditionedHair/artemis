package com.github.conditioner.artemis.ui.render

import com.github.conditioner.artemis.ui.chrome.MenuFontMetrics
import com.github.conditioner.artemis.ui.motion.Easings
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object MoonshotMark {
	const val SETTLED = Double.MAX_VALUE


	const val MENU_MILLIS = 800.0

	private const val MARK_MILLIS = 1_080.0

	const val MENU_TIME_SCALE = MARK_MILLIS / MENU_MILLIS

	private val apex = 24.0 to 4.0
	private val notch = 24.0 to 33.0
	private val leftFoot = 5.5 to 43.5
	private val rightFoot = 42.5 to 43.5

	fun draw(
		renderer: GuiRenderer,
		x: Double,
		y: Double,
		size: Double,
		elapsedMillis: Double = SETTLED,
		timeScale: Double = 1.0,
		moon: Color = Theme.moon,
		drawMoon: Boolean = true,
	) {
		if (size <= 0.0) return
		val unit = size / 48.0
		val t = if (elapsedMillis == SETTLED) SETTLED else elapsedMillis * timeScale
		if (size < 20.0) {
			renderer.drawTriangle(x + 24 * unit, y + 3 * unit, x + 44 * unit, y + 45 * unit, x + 24 * unit, y + 35 * unit, Theme.moonlight)
			renderer.drawTriangle(x + 24 * unit, y + 3 * unit, x + 24 * unit, y + 35 * unit, x + 4 * unit, y + 45 * unit, Theme.moonlight)
			if (drawMoon) renderer.drawDiscs(listOf(GuiRenderer.Disc(x + 41 * unit, y + 9 * unit, 7 * unit, moon)))
			return
		}
		val orbit = Motion.segment(t, 480.0, 600.0, Easings.standard)
		if (orbit > 0.0) drawOrbit(renderer, x, y, unit, orbit, moon)
		facet(renderer, x, y, unit, t, 0.0, -1.0, leftFoot, Theme.moonlight)
		facet(renderer, x, y, unit, t, 70.0, 1.0, rightFoot, Theme.violet)
		if (!drawMoon) return
		val moonScale = Motion.segment(t, 380.0, 420.0, Easings.spring)
		if (moonScale > 0.0) {
			renderer.drawDiscs(listOf(GuiRenderer.Disc(x + 40.5 * unit, y + 9.5 * unit, 5.0 * unit * moonScale, moon)))
		}
	}

	private fun facet(
		renderer: GuiRenderer,
		x: Double,
		y: Double,
		unit: Double,
		t: Double,
		start: Double,
		side: Double,
		foot: Pair<Double, Double>,
		color: Color,
	) {
		val travel = Motion.segment(t, start, 460.0, Easings.spring)
		val fade = Motion.segment(t, start, 200.0, Easings.linear)
		if (fade <= 0.0) return
		val rest = 1 - travel
		val angle = Math.toRadians(8.0 * side * rest)
		val dx = 9.0 * side * rest
		val dy = 9.0 * rest
		val points = listOf(apex, notch, foot)
		val cx = points.sumOf { it.first } / 3
		val cy = points.sumOf { it.second } / 3
		val placed = points.map { (px, py) ->
			val rx = (px - cx) * cos(angle) - (py - cy) * sin(angle) + cx + dx
			val ry = (px - cx) * sin(angle) + (py - cy) * cos(angle) + cy + dy
			x + rx * unit to y + ry * unit
		}
		val tinted = Color(color.red, color.green, color.blue, (color.alpha * fade.coerceIn(0.0, 1.0)).roundToInt())
		renderer.drawTriangle(
			placed[0].first, placed[0].second,
			placed[1].first, placed[1].second,
			placed[2].first, placed[2].second,
			tinted,
		)
	}

	private fun drawOrbit(
		renderer: GuiRenderer,
		x: Double,
		y: Double,
		unit: Double,
		fraction: Double,
		moon: Color,
	) {
		val steps = 48
		val color = Color(moon.red, moon.green, moon.blue, (moon.alpha * 0.75).roundToInt())
		val radius = maxOf(0.45 * unit, 0.35)
		val discs = ArrayList<GuiRenderer.Disc>()
		for (step in 0..(steps * fraction.coerceIn(0.0, 1.0)).toInt()) {
			val s = step.toDouble() / steps
			val inverse = 1 - s
			val px = inverse * inverse * inverse * 4.5 + 3 * inverse * inverse * s * 8 + 3 * inverse * s * s * 24 + s * s * s * 35.5
			val py = inverse * inverse * inverse * 30 + 3 * inverse * inverse * s * 17 + 3 * inverse * s * s * 9 + s * s * s * 10.5
			discs.add(GuiRenderer.Disc(x + px * unit, y + py * unit, radius, color))
		}
		renderer.drawDiscs(discs)
	}

	fun drawWordmark(
		renderer: GuiRenderer,
		x: Double,
		y: Double,
		scale: Double,
		elapsedMillis: Double = SETTLED,
		color: Color = Theme.text,
		moon: Color = Theme.moon,
	): Double {
		val word = "artemis"
		val bold = if (scale >= 1.6) 0.25 * scale else 0.0
		val atlas = renderer.fontHeight == 12 && renderer.stringWidth(word) == MenuFontMetrics.width(word)
		word.forEachIndexed { index, letter ->
			val rise = Motion.segment(elapsedMillis, 640.0 + index * 40.0, 420.0, Easings.standard)
			val fade = Motion.segment(elapsedMillis, 640.0 + index * 40.0, 260.0, Easings.linear)
			if (fade <= 0.0) return@forEachIndexed
			val pen = x + renderer.stringWidth(word.take(index)) * scale
			val top = y + 4.0 * scale * (1 - rise)
			val tint = Color(color.red, color.green, color.blue, (color.alpha * fade).roundToInt())
			if (letter == 'i' && atlas) {
				val s = MenuFontMetrics.SCALE
				val glyphTop = 10.0 - 58 * s
				renderer.drawRectangle(pen + 5 * s * scale, top + (glyphTop + 30 * s) * scale, 5 * s * scale + bold, 28 * s * scale, tint)
				val drop = Motion.segment(elapsedMillis, 1_150.0, 520.0, Easings.spring)
				if (drop > 0.0) {
					val dotY = top + (glyphTop + 22.5 * s - 7.0 * (1 - drop)) * scale
					renderer.drawDiscs(listOf(GuiRenderer.Disc(pen + 7.5 * s * scale + bold / 2, dotY, 4.6 * s * scale, moon)))
				}
			} else {
				renderer.drawString(letter.toString(), pen, top, scale, scale, tint)
				if (bold > 0.0) renderer.drawString(letter.toString(), pen + bold, top, scale, scale, tint)
			}
		}
		return renderer.stringWidth(word) * scale + bold
	}
}
