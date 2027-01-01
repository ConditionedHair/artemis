package com.github.conditioner.artemis.ui.motion

import java.awt.Color
import kotlin.math.abs
import kotlin.math.roundToInt

fun interface Easing {
	fun ease(progress: Double): Double
}

object Easings {
	val linear = Easing { it }

	val quick = cubicBezier(0.2, 0.0, 0.0, 1.0)

	val standard = cubicBezier(0.2, 0.8, 0.2, 1.0)

	val settle = cubicBezier(0.16, 1.0, 0.3, 1.0)

	val exit = cubicBezier(0.4, 0.0, 1.0, 1.0)

	fun cubicBezier(x1: Double, y1: Double, x2: Double, y2: Double): Easing {
		require(x1 in 0.0..1.0 && x2 in 0.0..1.0) { "Bezier x control points must be in 0..1" }
		fun sample(a: Double, b: Double, t: Double): Double {
			val inverse = 1 - t
			return 3 * inverse * inverse * t * a + 3 * inverse * t * t * b + t * t * t
		}
		fun slope(a: Double, b: Double, t: Double): Double {
			val inverse = 1 - t
			return 3 * inverse * inverse * a + 6 * inverse * t * (b - a) + 3 * t * t * (1 - b)
		}
		return Easing { progress ->
			when {
				progress <= 0.0 -> 0.0
				progress >= 1.0 -> 1.0
				else -> {
					var t = progress
					repeat(8) {
						val error = sample(x1, x2, t) - progress
						val gradient = slope(x1, x2, t)
						if (abs(error) < 1e-6 || abs(gradient) < 1e-6) return@repeat
						t = (t - error / gradient).coerceIn(0.0, 1.0)
					}
					if (abs(sample(x1, x2, t) - progress) > 1e-4) {
						var low = 0.0
						var high = 1.0
						repeat(30) {
							t = (low + high) / 2
							if (sample(x1, x2, t) < progress) low = t else high = t
						}
					}
					sample(y1, y2, t)
				}
			}
		}
	}
}

enum class MotionToken(val millis: Long, val easing: Easing) {
	TOUCH(160, Easings.quick),
	LINE(200, Easings.quick),
	LEAD(140, Easings.quick),
	TRAIL(280, Easings.quick),
	FOLD(240, Easings.quick),
	SCROLL(220, Easings.settle),
	ARRIVE(260, Easings.settle),
	ENTER(320, Easings.settle),
	GLIDE(360, Easings.settle),
	DRAW(420, Easings.settle),
	EXIT(140, Easings.exit),
	CAMERA(260, Easings.standard),
}

object Motion {
	@Volatile var reduced = false

	var clock: () -> Long = System::nanoTime

	fun now(): Long = clock()

	fun segment(
		elapsedMillis: Double,
		startMillis: Double,
		durationMillis: Double,
		easing: Easing,
		essential: Boolean = false,
	): Double {
		if (reduced && !essential) return 1.0
		if (durationMillis <= 0.0) return if (elapsedMillis >= startMillis) 1.0 else 0.0
		val linear = ((elapsedMillis - startMillis) / durationMillis).coerceIn(0.0, 1.0)
		return easing.ease(linear)
	}

	fun travel(distance: Double) = if (reduced) 0.0 else distance

	fun delay(millis: Long) = if (reduced) 0L else millis

	fun mix(from: Double, to: Double, progress: Double) = from + (to - from) * progress

	fun mix(from: Color, to: Color, progress: Double): Color {
		val t = progress.coerceIn(0.0, 1.0)
		fun channel(a: Int, b: Int) = (a + (b - a) * t).roundToInt().coerceIn(0, 255)
		return Color(
			channel(from.red, to.red),
			channel(from.green, to.green),
			channel(from.blue, to.blue),
			channel(from.alpha, to.alpha),
		)
	}
}

class Animated(
	initial: Double,
	var token: MotionToken = MotionToken.TOUCH,
	private val essential: Boolean = false,
) {
	private var from = initial
	private var startNanos = 0L
	private var durationNanos = 0L
	private var easing = token.easing

	var target = initial
		private set

	val value: Double
		get() = valueAt(Motion.now())

	fun valueAt(nanos: Long): Double {
		if (Motion.reduced && !essential) return target
		if (durationNanos <= 0L) return target
		val elapsed = nanos - startNanos
		if (elapsed <= 0L) return from
		if (elapsed >= durationNanos) return target
		return Motion.mix(from, target, easing.ease(elapsed.toDouble() / durationNanos))
	}

	fun animateTo(next: Double, with: MotionToken = token, delayMillis: Long = 0L) {
		if (next == target) return
		val now = Motion.now()
		from = valueAt(now)
		target = next
		easing = with.easing
		startNanos = now + delayMillis * 1_000_000L
		durationNanos = with.millis * 1_000_000L
	}

	fun play(start: Double, end: Double, with: MotionToken = token, delayMillis: Long = 0L) {
		snapTo(start)
		animateTo(end, with, delayMillis)
	}

	fun snapTo(next: Double) {
		from = next
		target = next
		durationNanos = 0L
	}
}
