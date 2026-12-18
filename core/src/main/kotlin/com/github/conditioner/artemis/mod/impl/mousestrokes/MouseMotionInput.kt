package com.github.conditioner.artemis.mod.impl.mousestrokes

import com.github.conditioner.artemis.platform.PlatformInput

object MouseMotionInput {
	@JvmStatic
	fun capture(helper: Any) {
		PlatformInput.current.captureMouseMotion(helper)
	}
}

class MouseMotionTracker {
	private var yaw = 0.0
	private var pitch = 0.0

	fun record(deltaX: Int, deltaY: Int) {
		yaw += deltaX.toDouble()
		pitch -= deltaY.toDouble()
	}

	fun sample(source: Any): MouseMotionSample = MouseMotionSample(source, yaw, pitch)
}
