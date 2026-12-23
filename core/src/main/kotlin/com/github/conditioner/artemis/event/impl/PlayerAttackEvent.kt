package com.github.conditioner.artemis.event.impl

import com.github.conditioner.artemis.event.Event

class PlayerAttackEvent(val victim: Any?, val attacker: Any?) : Event()
