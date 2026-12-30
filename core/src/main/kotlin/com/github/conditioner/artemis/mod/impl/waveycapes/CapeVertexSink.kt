package com.github.conditioner.artemis.mod.impl.waveycapes

fun interface CapeVertexSink {
	fun vertex(x: Float, y: Float, z: Float, u: Float, v: Float, normalX: Float, normalY: Float, normalZ: Float)
}
