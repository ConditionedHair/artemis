package com.github.conditioner.artemis.ui.motion

internal class TextChange {
	private var text: String? = null
	private val arrival = Animated(1.0, MotionToken.ARRIVE, essential = true)

	val opacity: Double
		get() = arrival.value

	val rise: Double
		get() = Motion.travel(DISTANCE * (1 - arrival.value))

	fun show(next: String) {
		if (text != null && text != next) arrival.play(0.0, 1.0)
		text = next
	}

	private companion object {
		const val DISTANCE = 3.0
	}
}
