package com.github.conditioner.artemis.mod.impl.volumetricclouds

interface CloudBuffers<B : Any> {
	fun upload(mesh: CloudMesh): B

	fun release(buffer: B)
}
