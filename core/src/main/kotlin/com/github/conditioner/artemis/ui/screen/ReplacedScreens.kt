package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.ui.control.ControlStyle

object ReplacedScreens {
	private var failed = false

	val allowed: Boolean
		get() = !failed && ControlStyle.active && !ArtemisClient.platform.narrating

	fun attempt(action: () -> Unit): Boolean {
		if (failed) return false
		return try {
			action()
			true
		} catch (failure: Exception) {
			turnOff(failure)
		} catch (failure: LinkageError) {
			turnOff(failure)
		}
	}

	private fun turnOff(failure: Throwable): Boolean {
		if (!failed) System.err.println("[Artemis] Worlds screen turned off: $failure")
		failed = true
		return false
	}
}
