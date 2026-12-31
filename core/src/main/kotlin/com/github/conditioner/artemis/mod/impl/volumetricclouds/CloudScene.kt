package com.github.conditioner.artemis.mod.impl.volumetricclouds

class CloudScene(
	val cameraX: Double,
	val cameraY: Double,
	val cameraZ: Double,
	val matrix: FloatArray,
	val farthest: Float,
	val height: Double,
	val ticks: Double,
	val sunAngle: Float,
	val red: Float,
	val green: Float,
	val blue: Float,
	val depthScale: Float = 1f,
	val depthOffset: Float = 0f,
)
