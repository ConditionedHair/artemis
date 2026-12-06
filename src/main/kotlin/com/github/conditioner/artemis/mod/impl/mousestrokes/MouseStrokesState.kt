package com.github.conditioner.artemis.mod.impl.mousestrokes

import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.exp

/** Game-free motion history. Coordinates are normalised to the HUD's usable area. */
internal class MouseStrokesState {
	data class Point(val x: Double, val y: Double, val time: Long)

	private val history = ArrayDeque<Point>()
	val points: List<Point> get() = history.toList()
	var x = 0.0
		private set
	var y = 0.0
		private set
	private var source: Any? = null
	private var raw = false
	private var lastYaw = 0.0
	private var lastPitch = 0.0
	private var lastTime: Long? = null
	private var sampleTime: Long? = null

	fun reset() {
		history.clear()
		x = 0.0
		y = 0.0
		source = null
		lastTime = null
		sampleTime = null
	}

	fun update(
		now: Long,
		inputSource: Any,
		yaw: Double,
		pitch: Double,
		rawInput: Boolean,
		sensitivity: Double,
		range: Double,
		lifetimeMs: Double,
	) {
		if (!yaw.isFinite() || !pitch.isFinite()) {
			reset()
			return
		}
		val previous = lastTime
		if (source !== inputSource || raw != rawInput || previous == null || now < previous || now - previous > 250_000_000L) {
			reset()
			source = inputSource
			raw = rawInput
			lastYaw = yaw
			lastPitch = pitch
			lastTime = now
			return
		}
		val dt = (now - previous) / 1_000_000_000.0
		val horizontal = if (rawInput) yaw - lastYaw else wrapYaw(yaw - lastYaw)
		val gain = sensitivity.coerceIn(0.1, 5.0) / range.coerceIn(10.0, 200.0)
		x = settle((x * exp(-6.0 * dt) + horizontal * gain).coerceIn(-1.0, 1.0))
		y = settle((y * exp(-6.0 * dt) + (pitch - lastPitch) * gain).coerceIn(-1.0, 1.0))
		lastYaw = yaw
		lastPitch = pitch
		lastTime = now
		val lifetime = (lifetimeMs.coerceIn(100.0, 3000.0) * 1_000_000).toLong()
		while (history.isNotEmpty() && now - history.first.time >= lifetime) history.removeFirst()
		val elapsed = sampleTime?.let { now - it } ?: Long.MAX_VALUE
		if (elapsed >= SAMPLE_INTERVAL) {
			val tail = history.peekLast()
			if (x != 0.0 || y != 0.0 || (tail != null && (tail.x != 0.0 || tail.y != 0.0))) {
				history.addLast(Point(x, y, now))
			}
			sampleTime = now
		}
		while (history.size > 192) history.removeFirst()
	}

	private fun settle(value: Double) = if (abs(value) < 0.001) 0.0 else value

	companion object {
		private const val SAMPLE_INTERVAL = 16_666_667L

		internal fun wrapYaw(delta: Double): Double = ((delta + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
	}
}
