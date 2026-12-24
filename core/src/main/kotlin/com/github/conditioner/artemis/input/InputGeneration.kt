package com.github.conditioner.artemis.input

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.InputEvent

object InputGeneration {
	var current: Long = 0
		private set

	fun registerEvents() {
		EventManager.register<InputEvent> {
			if (it.code != 0 && it.action != InputEvent.Action.REPEAT) current++
		}
	}
}
