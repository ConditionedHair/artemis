package com.github.conditioner.artemis.platform

/** Effective live toggles, evaluated when the version adapter consumes player input. */
interface MovementPolicy {
	val sprint: Boolean
	val sneak: Boolean
}
