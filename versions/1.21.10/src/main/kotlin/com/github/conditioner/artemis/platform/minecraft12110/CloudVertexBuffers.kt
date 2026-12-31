package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudBuffers
import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudMesh
import com.mojang.blaze3d.buffers.GpuBuffer
import com.mojang.blaze3d.systems.RenderSystem

internal object CloudVertexBuffers : CloudBuffers<GpuBuffer> {
	override fun upload(mesh: CloudMesh): GpuBuffer =
		RenderSystem.getDevice().createBuffer({ "Artemis cloud tile" }, GpuBuffer.USAGE_VERTEX, mesh.vertices)

	override fun release(buffer: GpuBuffer) = buffer.close()
}
