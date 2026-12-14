package com.github.conditioner.artemis.ui.render

/** Model-space operations within the caller's existing matrix scope. */
interface ModelTransform {
	fun translate(x: Double, y: Double, z: Double)

	fun rotate(angle: Float, x: Float, y: Float, z: Float)
}
