package com.github.conditioner.artemis.event.impl

import com.github.conditioner.artemis.event.Event

class InputEvent(val code: Int, val action: Action) : Event() {
	constructor(code: Int, down: Boolean, repeat: Boolean) : this(
		code,
		when {
			!down -> Action.RELEASE
			repeat -> Action.REPEAT
			else -> Action.PRESS
		},
	)

	enum class Action {
		PRESS,
		REPEAT,
		RELEASE,
	}
}
