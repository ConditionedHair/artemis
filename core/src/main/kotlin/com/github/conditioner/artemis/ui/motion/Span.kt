package com.github.conditioner.artemis.ui.motion

class Span(
	start: Double,
	end: Double,
	private val lead: MotionToken = MotionToken.LEAD,
	private val trail: MotionToken = MotionToken.TRAIL,
) {
	private val from = Animated(start)
	private val to = Animated(end)

	val start: Double
		get() = from.value

	val end: Double
		get() = to.value

	fun moveTo(start: Double, end: Double) {
		val forward = start + end > from.target + to.target
		from.animateTo(start, if (forward) trail else lead)
		to.animateTo(end, if (forward) lead else trail)
	}

	fun snapTo(start: Double, end: Double) {
		from.snapTo(start)
		to.snapTo(end)
	}
}
