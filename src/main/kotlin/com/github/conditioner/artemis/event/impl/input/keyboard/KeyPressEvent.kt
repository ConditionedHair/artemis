package com.github.conditioner.artemis.event.impl.input.keyboard

import com.github.conditioner.artemis.event.Event
import com.github.conditioner.artemis.input.InputCodes

open class KeyPressEvent(
	val key: InputCodes.KeyMapping?,
	val character: Char,
	val isRepeatEvent: Boolean,
) : Event()
