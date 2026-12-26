package com.github.conditioner.artemis.ui.callback

import java.util.concurrent.CopyOnWriteArrayList

class ComponentEventBus {
	private class Subscription(val once: Boolean, val callback: (ComponentEvent) -> Unit)

	private val subscriptions = HashMap<Class<out ComponentEvent>, CopyOnWriteArrayList<Subscription>>()

	fun <T : ComponentEvent> on(type: Class<T>, once: Boolean, callback: (T) -> Unit) {
		subscriptions.getOrPut(type, ::CopyOnWriteArrayList).add(Subscription(once) { callback(type.cast(it)) })
	}

	fun listensFor(type: Class<out ComponentEvent>): Boolean = !subscriptions[type].isNullOrEmpty()

	fun emit(event: ComponentEvent) {
		val listeners = subscriptions[event.javaClass] ?: return
		for (subscription in listeners) {
			if (subscription.once) listeners.remove(subscription)
			subscription.callback(event)
		}
	}
}
