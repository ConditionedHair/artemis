package com.github.conditioner.artemis.mod.impl.volumetricclouds

class CloudDraw<B : Any>(val buffer: B, val firstVertex: Int, val vertexCount: Int, val placement: FloatArray)

class CloudFrame<B : Any>(val uniforms: FloatArray, val opacity: Float, val draws: List<CloudDraw<B>>)
