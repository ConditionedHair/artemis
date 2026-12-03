package com.github.conditioner.artemis.feature.reach

import com.github.conditioner.artemis.event.Event

open class PlayerAttackEvent(val victim: Any?, val attacker: Any?) : Event()
