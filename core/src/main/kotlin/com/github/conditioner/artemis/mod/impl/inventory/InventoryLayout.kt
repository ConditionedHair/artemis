package com.github.conditioner.artemis.mod.impl.inventory

/** Fixed slot identities, excluding the player's hotbar. All dimensions are unscaled GUI pixels. */
internal object InventoryLayout {
	const val SIZE = 27
	const val WIDTH = 176.0

	data class Slot(val x: Double, val y: Double)

	fun gridTop(vanilla: Boolean, titled: Boolean): Double =
		if (vanilla) (if (titled) 18.0 else 8.0) else (if (titled) 20.0 else 6.0)

	fun height(vanilla: Boolean, titled: Boolean): Double =
		if (vanilla) (if (titled) 78.0 else 68.0) else (if (titled) 80.0 else 66.0)

	fun slot(index: Int, vanilla: Boolean, titled: Boolean): Slot {
		require(index in 0 until SIZE)
		return Slot(8.0 + index % 9 * 18.0, gridTop(vanilla, titled) + index / 9 * 18.0)
	}
}
