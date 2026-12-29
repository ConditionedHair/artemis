package com.github.conditioner.artemis.mod.impl.skinlayers

enum class SkinDirection(val axis: Int, val sign: Int) {
	WEST(0, -1),
	EAST(0, 1),
	UP(1, -1),
	DOWN(1, 1),
	NORTH(2, -1),
	SOUTH(2, 1),
	;

	val opposite: SkinDirection
		get() = entries[ordinal xor 1]

	fun component(axis: Int): Float = if (axis == this.axis) sign.toFloat() else 0f
}
