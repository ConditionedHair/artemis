package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.waveycapes.CapeShape
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.core.Direction
import org.joml.Vector3f

internal class CapeCube :
	ModelPart.Cube(0, 0, -5f, 0f, -1f, 10f, 16f, 1f, 0f, 0f, 0f, false, 64f, 32f, Direction.entries.toSet()) {
	var shape: CapeShape? = null

	override fun compile(pose: PoseStack.Pose, consumer: VertexConsumer, light: Int, overlay: Int, color: Int) {
		val shape = shape ?: return super.compile(pose, consumer, light, overlay, color)
		val matrix = pose.pose()
		shape.write { x, y, z, u, v, normalX, normalY, normalZ ->
			matrix.transformPosition(x, y, z, position)
			pose.transformNormal(normalX, normalY, normalZ, normal)
			consumer.addVertex(position.x, position.y, position.z, color, u, v, overlay, light, normal.x, normal.y, normal.z)
		}
	}

	companion object {
		private val position = Vector3f()
		private val normal = Vector3f()
		private val vanilla = CapeCube()

		fun replacing(cube: ModelPart.Cube): ModelPart.Cube = if (cube.isCape) CapeCube() else cube

		private val ModelPart.Cube.isCape: Boolean
			get() =
				minX == vanilla.minX &&
					minY == vanilla.minY &&
					minZ == vanilla.minZ &&
					maxX == vanilla.maxX &&
					maxY == vanilla.maxY &&
					maxZ == vanilla.maxZ &&
					vertices == vanilla.vertices

		private val ModelPart.Cube.vertices: List<ModelPart.Vertex>
			get() = polygons.flatMap { it.vertices().asList() }
	}
}
