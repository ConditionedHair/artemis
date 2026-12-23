package com.github.conditioner.artemis.ui.splash

import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal object WaxingMoon {
	private class Crater(val dx: Double, val dy: Double, val radius: Double)

	private const val ROWS = 49
	private val craterColor = Color(0xea68b3)
	private val craterLayout = listOf(
		Crater(-0.40, -0.30, 0.20),
		Crater(0.32, -0.44, 0.12),
		Crater(0.20, 0.20, 0.26),
		Crater(-0.40, 0.42, 0.13),
		Crater(0.64, 0.02, 0.08),
		Crater(-0.06, -0.66, 0.08),
	)

	fun draw(
		renderer: GuiRenderer,
		x: Double,
		y: Double,
		radius: Double,
		phase: Double,
		craters: Double,
		presence: Double = 1.0,
	) {
		if (radius <= 0.0 || presence <= 0.0) return
		fun emerging(color: Color) = Motion.mix(Theme.ink, color, presence)
		val terminator = 1 - 2 * phase
		if (phase > 0.0) renderer.drawTriangleStrip(side(x, y, radius, terminator, 1.0), emerging(Theme.moon))
		if (craters > 0.0) {
			val tint = emerging(craterColor)
			val faded = Color(tint.red, tint.green, tint.blue, (255 * craters.coerceAtMost(1.0)).roundToInt())
			for (crater in craterLayout) {
				renderer.drawArc(
					x + crater.dx * radius, y + crater.dy * radius, crater.radius * radius, 0, 360, faded,
				)
			}
		}
		if (phase < 1.0) renderer.drawTriangleStrip(side(x, y, radius, -1.0, terminator), emerging(Theme.raised))
	}

	private fun side(x: Double, y: Double, radius: Double, from: Double, to: Double): List<Pair<Double, Double>> =
		(0 until ROWS).flatMap { row ->
			val angle = Math.PI * (row.toDouble() / (ROWS - 1) - 0.5)
			val edge = cos(angle) * radius
			val rowY = y + sin(angle) * radius
			listOf(x + from * edge to rowY, x + to * edge to rowY)
		}
}
