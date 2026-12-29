package com.github.conditioner.artemis.ui.render

interface ModelTransform {
	fun translate(x: Double, y: Double, z: Double)

	fun rotate(angle: Float, x: Float, y: Float, z: Float)

	fun scale(x: Float, y: Float, z: Float)
}
