package com.github.conditioner.artemis.event

open class Event

fun Event.call() {
	EventManager.call(this)
}
