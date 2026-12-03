package com.github.conditioner.artemis.event.input.keyboard

import com.github.conditioner.artemis.event.Event
import com.github.conditioner.artemis.input.InputCodes

open class KeyReleaseEvent(val key: InputCodes.KeyMapping?) : Event()
