package com.github.conditioner.artemis.platform

import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.mod.impl.keystrokes.KeyBindingAccess.Keybind
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseMotionSample

/** Hardware polling on the game thread. An uninstalled adapter reports no held inputs. */
interface GameInput {
	fun isDown(mapping: InputCodes.InputMapping): Boolean = false

	val playerIdentity: Any? get() = null

	/** Normalised binding codes: keyboard positive, mouse button minus 100, unbound zero. */
	fun bindingCode(key: Keybind): Int = 0

	fun held(code: Int): Boolean = false

	fun keyName(code: Int): String? = null

	/** Advance vanilla's queue exactly once and report presses to KeystrokesInput. */
	fun nextMouseEvent(): Boolean = false

	fun nextKeyboardEvent(): Boolean = false

	/** Observe already-consumed deltas; never consume another hardware sample. */
	fun captureMouseMotion(helper: Any) {}

	/** Null while unfocused, in a screen, or outside a world. */
	fun sampleMouseMotion(raw: Boolean): MouseMotionSample? = null

	fun binding(key: Keybind): InputCodes.InputMapping? = null

	/** Install native input handling; evaluate the live policy at movement consumption, not here. */
	fun updateMovement(policy: MovementPolicy) {}
}

/** Installed by version bootstrap before constructing features; safe before client initialisation. */
object PlatformInput {
	@Volatile
	var current: GameInput = object : GameInput {}
}
