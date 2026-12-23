package com.github.conditioner.artemis.event.impl

import com.github.conditioner.artemis.event.Event
import com.github.conditioner.artemis.input.InputCodes

class KeyReleaseEvent(val key: InputCodes.KeyMapping?) : Event()
