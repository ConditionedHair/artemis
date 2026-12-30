package com.github.conditioner.artemis.mod.impl.freelook

import com.github.conditioner.artemis.platform.CameraRotation
import com.github.conditioner.artemis.platform.Perspective

class FreelookSession(start: CameraRotation, val previousPerspective: Perspective) {
	var rotation = start
		private set

	fun turn(yaw: Float, pitch: Float) {
		rotation = CameraRotation(rotation.yaw + yaw, (rotation.pitch + pitch).coerceIn(-MAX_PITCH, MAX_PITCH))
	}

	private companion object {
		const val MAX_PITCH = 90F
	}
}
