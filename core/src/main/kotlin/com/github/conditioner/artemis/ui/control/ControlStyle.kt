package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.client.ClientPreferences

object ControlStyle {
	private var failed = false

	val active: Boolean
		get() = !failed && ClientPreferences.styledMenus.value

	fun attempt(draw: () -> Unit): Boolean {
		if (!active) return false
		return try {
			draw()
			true
		} catch (failure: Exception) {
			turnOff(failure)
		} catch (failure: LinkageError) {
			turnOff(failure)
		}
	}

	private fun turnOff(failure: Throwable): Boolean {
		if (!failed) System.err.println("[Artemis] Styled menus turned off: $failure")
		failed = true
		return false
	}
}
