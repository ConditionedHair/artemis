package com.github.conditioner.artemis.mod.impl.waveycapes

import kotlin.math.IEEErem
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal class CapeSimulation {
	private var previous = restingPoints()
	private var current = restingPoints()
	private var lastTick: Int? = null
	private var bodyYaw = 0F
	private var ripplePhase = 0F

	fun advance(tick: Int, weight: Float, wind: Boolean, motion: () -> CapeMotion) {
		val elapsed = lastTick?.let { tick - it }
		if (elapsed == 0) return
		lastTick = tick
		val moved = motion()
		if (elapsed == null || elapsed !in 1..MAX_MISSED_TICKS || moved.isTeleport) rest(moved.bodyYaw)
		else repeat(elapsed) { step(moved, weight, wind) }
	}

	fun points(partialTicks: Float): FloatArray =
		FloatArray(current.size) { previous[it] + (current[it] - previous[it]) * partialTicks }

	private fun rest(yaw: Float) {
		restingPoints().copyInto(previous)
		restingPoints().copyInto(current)
		bodyYaw = yaw
	}

	private fun step(motion: CapeMotion, weight: Float, wind: Boolean) {
		val turn = (motion.bodyYaw - bodyYaw).toDouble().IEEErem(360.0).toFloat() * RADIANS
		bodyYaw = motion.bodyYaw
		val yawSin = sin(bodyYaw * RADIANS)
		val yawCos = cos(bodyYaw * RADIANS)
		val leanSin = sin(motion.bodyLean)
		val leanCos = cos(motion.bodyLean)

		val sideways = airflow(-(motion.x * yawCos + motion.z * yawSin))
		val backward = airflow(motion.z * yawCos - motion.x * yawSin)
		val downward = airflow(motion.y) * VERTICAL_DRAG
		val gravity = GRAVITY * weight * if (motion.inWater) WATER_GRAVITY else 1F
		val drag = if (motion.inWater) DRAG * WATER_DRAG else DRAG
		val pushX = sideways * drag * SIDEWAYS_DRAG
		val pushY = (downward * leanCos + backward * leanSin) * drag + gravity * leanCos
		val pushZ = (backward * leanCos - downward * leanSin) * drag - gravity * leanSin

		val speed = sqrt(sideways * sideways + backward * backward + downward * downward)
		val ripple = speed * SPEED_RIPPLE + if (wind) WIND_RIPPLE else 0F
		ripplePhase = (ripplePhase + RIPPLE_SPEED + speed * RIPPLE_SPEED) % (2 * PI.toFloat())
		val momentum = if (motion.inWater) WATER_MOMENTUM else MOMENTUM

		val next = previous
		for (row in 1..ROWS) {
			val at = row * AXES
			val wave = sin(ripplePhase - row * RIPPLE_SPACING) * ripple * row / ROWS
			val swing = -turn * (current[at + 2] + TURN_LEVER) * TURN_FORCE
			next[at] = current[at] + (current[at] - previous[at]) * momentum + pushX + swing
			next[at + 1] = current[at + 1] + (current[at + 1] - previous[at + 1]) * momentum + pushY
			next[at + 2] = current[at + 2] + (current[at + 2] - previous[at + 2]) * momentum + pushZ + wave
		}
		connect(next)
		previous = current
		current = next
	}

	private fun connect(points: FloatArray) {
		var lastX = 0F
		var lastY = REST_DOWN
		var lastZ = REST_BACK
		for (row in 1..ROWS) {
			val at = row * AXES
			val above = at - AXES
			var x = points[at] - points[above]
			var y = points[at + 1] - points[above + 1]
			var z = points[at + 2] - points[above + 2]
			val length = sqrt(x * x + y * y + z * z).coerceAtLeast(MIN_LENGTH)
			x = (x / length).coerceIn(-MAX_SIDEWAYS, MAX_SIDEWAYS)
			y = (y / length).coerceAtLeast(-MAX_LIFT)
			z /= length

			val bend = bendTowards(x * lastX + y * lastY + z * lastZ)
			x = lastX + (x - lastX) * bend
			y = lastY + (y - lastY) * bend
			z = lastZ + (z - lastZ) * bend
			val straightened = sqrt(x * x + y * y + z * z).coerceAtLeast(MIN_LENGTH)
			x /= straightened
			y /= straightened
			z /= straightened

			val clearance = row * REST_BACK - points[above + 2]
			if (z < clearance) {
				z = clearance
				y = sqrt((1 - x * x - z * z).coerceAtLeast(0F)) * if (y < 0) -1F else 1F
			}
			points[at] = points[above] + x
			points[at + 1] = points[above + 1] + y
			points[at + 2] = points[above + 2] + z
			lastX = x
			lastY = y
			lastZ = z
		}
	}

	private fun bendTowards(alignment: Float): Float {
		val apart = sqrt((2 - 2 * alignment).coerceAtLeast(0F))
		return if (apart * FLEXIBILITY <= MAX_BEND) FLEXIBILITY else MAX_BEND / apart
	}

	private fun airflow(speed: Double): Float = speed.toFloat().coerceIn(-MAX_AIRFLOW, MAX_AIRFLOW)

	private val CapeMotion.isTeleport: Boolean
		get() = x * x + y * y + z * z > TELEPORT_DISTANCE * TELEPORT_DISTANCE

	companion object {
		const val ROWS = 16
		const val AXES = 3

		private const val RADIANS = (PI / 180).toFloat()
		private const val REST_DOWN = 0.99452F
		private const val REST_BACK = 0.10453F
		private const val GRAVITY = 1.4F
		private const val DRAG = 5.6F
		private const val VERTICAL_DRAG = 0.3F
		private const val SIDEWAYS_DRAG = 0.5F
		private const val MOMENTUM = 0.8F
		private const val WATER_GRAVITY = 0.3F
		private const val WATER_DRAG = 0.6F
		private const val WATER_MOMENTUM = 0.6F
		private const val FLEXIBILITY = 0.75F
		private const val MAX_BEND = 0.35F
		private const val MAX_SIDEWAYS = 0.5F
		private const val MAX_LIFT = 0.3F
		private const val MAX_AIRFLOW = 1F
		private const val TURN_LEVER = 4F
		private const val TURN_FORCE = 0.4F
		private const val WIND_RIPPLE = 0.25F
		private const val SPEED_RIPPLE = 2F
		private const val RIPPLE_SPEED = 0.25F
		private const val RIPPLE_SPACING = 0.45F
		private const val MIN_LENGTH = 1e-4F
		private const val MAX_MISSED_TICKS = 10
		private const val TELEPORT_DISTANCE = 8.0

		private fun restingPoints() =
			FloatArray((ROWS + 1) * AXES) { index ->
				val row = index / AXES
				when (index % AXES) {
					0 -> 0F
					1 -> row * REST_DOWN
					else -> row * REST_BACK
				}
			}
	}
}
