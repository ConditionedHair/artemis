package com.github.conditioner.artemis.mod.impl.keystrokes

import com.github.conditioner.artemis.platform.PlatformInput

/** Minecraft binding codes: positive keyboard keys, mouse button minus 100, or unbound zero. */
object KeyBindingAccess {
	enum class Keybind {
		FORWARD,
		LEFT,
		BACK,
		RIGHT,
		JUMP,
		ATTACK,
		USE,
		SPRINT,
		SNEAK,
	}

	private var tickCodes = IntArray(Keybind.entries.size)
	private var tickHeld = BooleanArray(Keybind.entries.size)

	fun code(key: Keybind): Int = PlatformInput.current.bindingCode(key)

	fun label(key: Keybind): String {
		return when (val code = code(key)) {
			0 -> "NONE"
			-100 -> "LMB"
			-99 -> "RMB"
			-98 -> "MMB"
			in -97..-1 -> "MOUSE ${code + 101}"
			in 1..255 -> PlatformInput.current.keyName(code) ?: "KEY $code"
			else -> "NONE"
		}
	}

	/** Raw hardware state, intentionally unaffected by Minecraft screens or binding suppression. */
	fun held(key: Keybind, perTick: Boolean): Boolean {
		val code = code(key)
		if (code == 0) return false
		return if (perTick) tickCodes[key.ordinal] == code && tickHeld[key.ordinal] else PlatformInput.current.held(code)
	}

	internal fun snapshot() {
		val codes = IntArray(Keybind.entries.size) { code(Keybind.entries[it]) }
		val held = BooleanArray(codes.size) { PlatformInput.current.held(codes[it]) }
		tickCodes = codes
		tickHeld = held
	}

	internal fun reset() {
		tickCodes.fill(0)
		tickHeld.fill(false)
	}

}
