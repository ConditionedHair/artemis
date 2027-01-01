package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken

internal object HudGlide {
	class Shift(val x: Double, val y: Double, val scale: Double)

	private class Glide(private val x: Double, private val y: Double, private val scale: Double) {
		private val arrived = Animated(0.0, MotionToken.GLIDE).apply { animateTo(1.0) }

		val finished: Boolean
			get() = arrived.value >= 1.0

		fun shift(): Shift {
			val remaining = 1 - arrived.value
			return Shift(x * remaining, y * remaining, Motion.mix(1.0, scale, remaining))
		}
	}

	private val resting = Shift(0.0, 0.0, 1.0)
	private val glides = HashMap<HudMod, Glide>()

	fun start(mod: HudMod, x: Double, y: Double, scale: Double) {
		glides[mod] = Glide(x, y, scale)
	}

	fun stop(mod: HudMod) {
		glides.remove(mod)
	}

	fun stop() = glides.clear()

	fun shift(mod: HudMod): Shift {
		val glide = glides[mod] ?: return resting
		if (glide.finished) glides.remove(mod)
		return glide.shift()
	}
}
