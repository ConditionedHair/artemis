package com.github.conditioner.artemis.mod.impl.mousestrokes

import net.minecraft.util.MouseHelper

/**
 * Observes MouseHelper's already-consumed deltas, never Mouse.getDX/getDY. Raw samples are cumulative
 * physical counts, not sensitivity-scaled degrees, so camera clamping and smoothing cannot erase them.
 * Capture and HUD sampling both run on the client thread.
 */
internal object MouseMotionInput {
	private val tracker = MouseMotionTracker()

	@JvmStatic
	fun capture(helper: Any) {
		val mouse = helper as MouseHelper
		tracker.record(mouse.deltaX, mouse.deltaY)
	}

	fun sample(source: Any): MouseMotionSample = tracker.sample(source)
}

internal class MouseMotionTracker {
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
