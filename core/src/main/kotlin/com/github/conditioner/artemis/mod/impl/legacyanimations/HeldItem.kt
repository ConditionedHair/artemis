package com.github.conditioner.artemis.mod.impl.legacyanimations

enum class HeldItemUse {
	NONE,
	EAT,
	DRINK,
	BLOCK,
	BOW,
}

data class HeldItem(
	val use: HeldItemUse,
	val sprite: Boolean,
	val tool: Boolean = false,
	val rod: Boolean = false,
	val thinBlock: Boolean = false,
)
