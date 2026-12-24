package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.ui.motion.Motion

object HoldToConfirm {
	private const val HOLD_MILLIS = 1_000.0
	private const val LONGEST_FRAME_MILLIS = 50.0
	private const val DRAIN_MILLIS = 160.0
	private const val NANOS = 1_000_000.0
	private const val KEEP_HOLDING = "Keep holding"
	private const val HOLD_TO_DELETE = "Hold to delete"

	private class Attempt(
		val widget: Any,
		val target: Any,
		val held: () -> Boolean,
		val currentTarget: () -> Any?,
		val confirm: () -> Unit,
	) {
		var drawnAt: Long? = null
		var heldMillis = 0.0

		val progress: Double
			get() = (heldMillis / HOLD_MILLIS).coerceAtMost(1.0)

		val valid: Boolean
			get() = ControlStyle.active && held() && currentTarget() == target
	}

	private class Release(val widget: Any, val progress: Double) {
		val at = Motion.now()

		val remaining: Double
			get() = if (Motion.reduced) 0.0 else progress - (Motion.now() - at) / NANOS / DRAIN_MILLIS
	}

	private var attempt: Attempt? = null
	private var release: Release? = null

	init {
		EventManager.register<TickEvent> { tick() }
	}

	val holding: Boolean
		get() = attempt != null

	fun begin(
		widget: Any,
		target: Any,
		held: () -> Boolean,
		currentTarget: () -> Any?,
		confirm: () -> Unit,
	) {
		if (attempt?.drawnAt != null) return
		release = null
		attempt = Attempt(widget, target, held, currentTarget, confirm)
	}

	fun control(widget: Any, label: String, hovered: Boolean): Control {
		attempt?.takeIf { it.widget === widget }?.let { current ->
			val now = Motion.now()
			val since = (now - (current.drawnAt ?: now)) / NANOS
			current.drawnAt = now
			cancelIfInvalid()
			if (attempt === current) {
				current.heldMillis += since.coerceIn(0.0, LONGEST_FRAME_MILLIS)
				return Control.Hold(KEEP_HOLDING, current.progress)
			}
		}
		val last = release?.takeIf { it.widget === widget } ?: return Control.Hold(label, 0.0)
		val remaining = last.remaining
		if (remaining <= 0.0 && !hovered) release = null
		return Control.Hold(HOLD_TO_DELETE, remaining.coerceAtLeast(0.0))
	}

	fun tick() {
		cancelIfInvalid()
		val current = attempt ?: return
		if (current.progress < 1.0) return
		attempt = null
		current.confirm()
	}

	private fun cancelIfInvalid() {
		val current = attempt ?: return
		if (current.drawnAt == null || current.valid) return
		attempt = null
		release = Release(current.widget, current.progress)
	}
}
