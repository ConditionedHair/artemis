package com.github.conditioner.artemis.util

import java.awt.Color
import kotlin.math.roundToInt

private const val RAINBOW_CYCLE_MILLIS = 4000

fun Color.withAlpha(alpha: Int): Color = Color(red, green, blue, alpha)

fun Color.opaque(): Color = withAlpha(255)

fun Color.faded(opacity: Double): Color = withAlpha((alpha * opacity.coerceIn(0.0, 1.0)).roundToInt())

fun rainbow(x: Double = 0.0, y: Double = 0.0): Color {
	val phaseMillis = (System.currentTimeMillis() - (x * 10.0 - y * 10.0)).toLong()
	return Color(Color.HSBtoRGB((phaseMillis % RAINBOW_CYCLE_MILLIS).toFloat() / RAINBOW_CYCLE_MILLIS, 0.8f, 0.8f))
}
