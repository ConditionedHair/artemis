package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.Keybind

object KeyBindingAccess {
	private var tickCodes = IntArray(Keybind.entries.size)
	private var tickHeld = BooleanArray(Keybind.entries.size)

	fun code(key: Keybind): Int = ArtemisClient.platform.input.bindingCode(key)

	fun label(key: Keybind): String {
		return when (val code = code(key)) {
			0 -> "NONE"
			-100 -> "LMB"
			-99 -> "RMB"
			-98 -> "MMB"
			in -97..-1 -> "MOUSE ${code + 101}"
			in 1..255 -> ArtemisClient.platform.input.keyName(code) ?: "KEY $code"
			else -> "NONE"
		}
	}

	fun held(key: Keybind, perTick: Boolean): Boolean {
		val code = code(key)
		if (code == 0) return false
		return if (perTick) tickCodes[key.ordinal] == code && tickHeld[key.ordinal] else ArtemisClient.platform.input.isDown(code)
	}

	internal fun snapshot() {
		val codes = IntArray(Keybind.entries.size) { code(Keybind.entries[it]) }
		val held = BooleanArray(codes.size) { ArtemisClient.platform.input.isDown(codes[it]) }
		tickCodes = codes
		tickHeld = held
	}

	internal fun reset() {
		tickCodes.fill(0)
		tickHeld.fill(false)
	}
}
