package com.github.conditioner.artemis.event

abstract class Event

fun Event.call() {
	EventManager.call(this)
}
