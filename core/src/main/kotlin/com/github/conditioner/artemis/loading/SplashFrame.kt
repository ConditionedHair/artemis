package com.github.conditioner.artemis.loading

/** An ordered set of quads on a logical canvas, independent of the window and graphics context. */
data class SplashFrame(val background: Int, val batches: List<Batch>) {
	data class Batch(val rgb: Int, val texture: SplashTexture?, val quads: List<Quad>)

	data class Quad(
		val left: Double, val top: Double, val right: Double, val bottom: Double,
		val u0: Double = 0.0, val v0: Double = 0.0, val u1: Double = 1.0, val v1: Double = 1.0,
	)

	companion object {
		const val WIDTH = 960.0
		const val HEIGHT = 600.0
	}
}
