package com.github.conditioner.artemis.mod.impl.mousestrokes

import com.github.conditioner.artemis.platform.PlatformInput

data class MouseMotionSample(val source: Any, val yaw: Double, val pitch: Double)

/** Sampling delegates game access without resolving native types in shared HUD code. */
object MouseMotionAccess {
	fun sample(raw: Boolean): MouseMotionSample? = PlatformInput.current.sampleMouseMotion(raw)
}

/** Identity, not equality, defines a continuous stream of motion. */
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
