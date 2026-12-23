package com.github.conditioner.artemis.platform

import com.github.conditioner.artemis.input.InputCodes

interface GameInput {
	val mouseX: Double
	val mouseY: Double

	fun pollMouseWheel(): Int

	fun isDown(mapping: InputCodes.InputMapping): Boolean

	fun isDown(code: Int): Boolean

	fun keyName(code: Int): String?

	fun bindingCode(key: Keybind): Int

	fun binding(key: Keybind): InputCodes.InputMapping?

	fun sampleMouseMotion(raw: Boolean): MouseMotionSample?

	fun updateMovement(policy: MovementPolicy)
}
