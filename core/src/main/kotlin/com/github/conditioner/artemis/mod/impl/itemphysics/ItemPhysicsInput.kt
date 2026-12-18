package com.github.conditioner.artemis.mod.impl.itemphysics

data class ItemPhysicsInput(
	val x: Double,
	val y: Double,
	val z: Double,
	val groundScaleY: Float,
	val bobOffset: Float,
	val onGround: Boolean,
	val motionX: Double,
	val motionY: Double,
)
