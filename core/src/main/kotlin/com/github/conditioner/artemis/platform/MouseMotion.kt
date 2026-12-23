package com.github.conditioner.artemis.platform

data class MouseMotionSample(val source: Any, val yaw: Double, val pitch: Double)

class MouseMotionTracker {
	private var yaw = 0.0
	private var pitch = 0.0

	fun record(deltaX: Double, deltaY: Double) {
		yaw += deltaX
		pitch += deltaY
	}

	fun sample(source: Any): MouseMotionSample = MouseMotionSample(source, yaw, pitch)
}

class MouseMotionSession {
	private var world: Any? = null
	private var player: Any? = null
	private var session: Any? = null
	private var raw = false
	private var token: Any? = null

	fun source(world: Any, player: Any, session: Any, raw: Boolean): Any {
		if (token == null || this.world !== world || this.player !== player || this.session !== session || this.raw != raw) {
			this.world = world
			this.player = player
			this.session = session
			this.raw = raw
			token = Any()
		}
		return checkNotNull(token)
	}

	fun reset() {
		world = null
		player = null
		session = null
		token = null
	}
}
