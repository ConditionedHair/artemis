package com.github.conditioner.artemis.event

/** Dispatches synchronously through the client event manager. */
fun Event.call() {
    EventManager.call(this)
}
