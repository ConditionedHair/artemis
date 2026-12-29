package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.skinlayers.SkinBox
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinMask
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinMesh
import net.minecraft.client.renderer.GLAllocation
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11

internal class SkinLayerLists(private val mask: SkinMask) {
	private val lists = arrayOfNulls<Int>(SkinBox.entries.size)

	operator fun get(box: SkinBox): Int =
		lists[box.ordinal] ?: compile(SkinMesh.build(mask, box)).also { lists[box.ordinal] = it }

	fun release() {
		lists.filterNotNull().filter { it != EMPTY }.forEach(GLAllocation::deleteDisplayLists)
		lists.fill(null)
	}

	private fun compile(mesh: SkinMesh): Int {
		if (mesh.isEmpty) return EMPTY
		val list = GLAllocation.generateDisplayLists(1)
		val tessellator = Tessellator.getInstance()
		val buffer = tessellator.worldRenderer
		GL11.glNewList(list, GL11.GL_COMPILE)
		buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.OLDMODEL_POSITION_TEX_NORMAL)
		for (offset in mesh.vertices.indices step SkinMesh.VERTEX_SIZE) {
			val direction = mesh.directions[offset / SkinMesh.QUAD_SIZE]
			buffer
				.pos(mesh.vertices[offset].toDouble(), mesh.vertices[offset + 1].toDouble(), mesh.vertices[offset + 2].toDouble())
				.tex(mesh.vertices[offset + 3].toDouble(), mesh.vertices[offset + 4].toDouble())
				.normal(direction.component(0), direction.component(1), direction.component(2))
				.endVertex()
		}
		tessellator.draw()
		GL11.glEndList()
		return list
	}

	companion object {
		const val EMPTY = 0
	}
}
