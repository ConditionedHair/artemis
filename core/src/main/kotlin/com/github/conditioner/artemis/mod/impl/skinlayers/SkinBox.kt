package com.github.conditioner.artemis.mod.impl.skinlayers

enum class SkinBox(
	val u: Int,
	val v: Int,
	val width: Int,
	val height: Int,
	val depth: Int,
	val x: Int,
	val y: Int,
	val z: Int,
	val grow: Float,
) {
	HAT(32, 0, 8, 8, 8, -4, -8, -4, 0.5f),
	HEAD(32, 0, 8, 8, 8, -4, -8, -4, 0.25f),
	JACKET(16, 32, 8, 12, 4, -4, 0, -2, 0.25f),
	LEFT_SLEEVE(48, 48, 4, 12, 4, -1, -2, -2, 0.25f),
	RIGHT_SLEEVE(40, 32, 4, 12, 4, -3, -2, -2, 0.25f),
	SLIM_LEFT_SLEEVE(48, 48, 3, 12, 4, -1, -2, -2, 0.25f),
	SLIM_RIGHT_SLEEVE(40, 32, 3, 12, 4, -2, -2, -2, 0.25f),
	LEFT_TROUSERS(0, 48, 4, 12, 4, -2, 0, -2, 0.25f),
	RIGHT_TROUSERS(0, 32, 4, 12, 4, -2, 0, -2, 0.25f),
}
