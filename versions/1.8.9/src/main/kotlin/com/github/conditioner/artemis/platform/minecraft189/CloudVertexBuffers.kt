package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudBuffers
import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudMesh
import org.lwjgl.opengl.GL15

internal object CloudVertexBuffers : CloudBuffers<Int> {
	override fun upload(mesh: CloudMesh): Int {
		val buffer = GL15.glGenBuffers()
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer)
		GL15.glBufferData(GL15.GL_ARRAY_BUFFER, mesh.vertices, GL15.GL_STATIC_DRAW)
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0)
		return buffer
	}

	override fun release(buffer: Int) = GL15.glDeleteBuffers(buffer)
}
