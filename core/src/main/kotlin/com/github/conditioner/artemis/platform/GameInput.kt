package com.github.conditioner.artemis.platform

import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.mod.impl.keystrokes.KeyBindingAccess.Keybind
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseMotionSample

interface GameInput {
	fun isDown(mapping: InputCodes.InputMapping): Boolean = false

	val playerIdentity: Any? get() = null

	fun bindingCode(key: Keybind): Int = 0

	fun held(code: Int): Boolean = false

	fun keyName(code: Int): String? = null

	fun nextMouseEvent(): Boolean = false

	fun nextKeyboardEvent(): Boolean = false

	fun captureMouseMotion(helper: Any) {}

	fun sampleMouseMotion(raw: Boolean): MouseMotionSample? = null

	fun binding(key: Keybind): InputCodes.InputMapping? = null

	fun updateMovement(policy: MovementPolicy) {}
}

object PlatformInput {
	@Volatile
	var current: GameInput = object : GameInput {}
}
