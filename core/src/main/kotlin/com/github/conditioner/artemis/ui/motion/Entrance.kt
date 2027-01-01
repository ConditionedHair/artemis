package com.github.conditioner.artemis.ui.motion

import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.Component

internal class Entrance(
	private val component: Component<*>,
	private var fromX: Double = 0.0,
	private var fromY: Double = RISE,
) {
	private val shown = Animated(1.0, MotionToken.ARRIVE, essential = true)

	init {
		component.on<Updated> { apply() }
	}

	fun play(delayMillis: Long = 0L, x: Double = fromX, y: Double = fromY) {
		fromX = x
		fromY = y
		shown.play(0.0, 1.0, delayMillis = Motion.delay(delayMillis))
		apply()
	}

	private fun apply() {
		val remaining = 1 - shown.value
		component.opacity = 1 - remaining
		component.offsetX = Motion.travel(fromX * remaining)
		component.offsetY = Motion.travel(fromY * remaining)
	}

	companion object {
		const val RISE = 4.0
	}
}
