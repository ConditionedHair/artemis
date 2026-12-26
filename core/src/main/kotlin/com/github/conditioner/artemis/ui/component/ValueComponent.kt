package com.github.conditioner.artemis.ui.component

import com.github.conditioner.artemis.ui.style.ComponentStyles

class ChangeListeners<T> {
	private val listeners = mutableListOf<(T) -> Unit>()

	fun add(listener: (T) -> Unit) {
		listeners.add(listener)
	}

	fun notify(value: T) = listeners.forEach { it(value) }
}

abstract class ValueComponent<T, S : ComponentStyles> : Component<S>() {
	private val changes = ChangeListeners<T>()

	fun onChange(listener: (T) -> Unit) = changes.add(listener)

	protected fun changed(value: T) = changes.notify(value)
}
