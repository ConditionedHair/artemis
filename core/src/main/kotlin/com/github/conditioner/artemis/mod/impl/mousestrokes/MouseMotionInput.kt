package com.github.conditioner.artemis.mod.impl.mousestrokes

import com.github.conditioner.artemis.platform.PlatformInput

/**
 * Observes MouseHelper's already-consumed deltas, never Mouse.getDX/getDY. Raw samples are cumulative
 * physical counts, not sensitivity-scaled degrees, so camera clamping and smoothing cannot erase them.
 * Capture and HUD sampling both run on the client thread.
 */
object MouseMotionInput {
	/** Stable JVM hook descriptor for the version-local MouseHelper transformer. */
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
		// LWJGL positive Y is up, whereas Minecraft positive pitch looks down.
		pitch -= deltaY.toDouble()
	}

	/** Reading is non-consuming, including when the HUD is sampled more often than input arrives. */
	fun sample(source: Any): MouseMotionSample = MouseMotionSample(source, yaw, pitch)
}
