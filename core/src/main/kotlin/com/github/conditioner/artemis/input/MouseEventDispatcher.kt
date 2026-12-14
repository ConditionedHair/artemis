package com.github.conditioner.artemis.input

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.input.mouse.MouseClickEvent
import com.github.conditioner.artemis.event.impl.input.mouse.MouseDragEvent
import com.github.conditioner.artemis.event.impl.input.mouse.MouseReleaseEvent

/** Game-thread event dispatch with a single held button. Adapters supply button changes and movement. */
object MouseEventDispatcher {
	private var heldButton: Int? = null

	fun buttonChanged(button: Int, pressed: Boolean) {
		if (pressed) {
			heldButton = button
			MouseClickEvent(button).call()
		} else {
			heldButton = null
			MouseReleaseEvent(button).call()
		}
	}

	fun moved() {
		heldButton?.let { MouseDragEvent(it).call() }
	}
}
