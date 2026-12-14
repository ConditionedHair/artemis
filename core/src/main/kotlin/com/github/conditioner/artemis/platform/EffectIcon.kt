package com.github.conditioner.artemis.platform

/** Version-supplied image region; shared HUDs do not know native potion atlas layouts. */
data class EffectIcon(
	val texture: String,
	val x: Double,
	val y: Double,
	val width: Double,
	val height: Double,
	val textureWidth: Double,
	val textureHeight: Double,
)
