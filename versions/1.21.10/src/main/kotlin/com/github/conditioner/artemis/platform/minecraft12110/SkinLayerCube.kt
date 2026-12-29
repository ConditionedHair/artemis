package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.skinlayers.SkinBox
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinDirection
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinMask
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinMesh
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinMeshes
import com.mojang.blaze3d.ProjectionType
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.core.Direction
import org.joml.Matrix4f
import org.joml.Vector3f

internal class SkinLayerCube(val box: SkinBox) :
	ModelPart.Cube(
		box.u,
		box.v,
		box.x.toFloat(),
		box.y.toFloat(),
		box.z.toFloat(),
		box.width.toFloat(),
		box.height.toFloat(),
		box.depth.toFloat(),
		box.grow,
		box.grow,
		box.grow,
		false,
		SkinMask.SIZE.toFloat(),
		SkinMask.SIZE.toFloat(),
		Direction.entries.toSet(),
	) {
	var handSkin: SkinMeshes? = null

	override fun compile(pose: PoseStack.Pose, consumer: VertexConsumer, light: Int, overlay: Int, color: Int) {
		val mesh = Minecraft12110SkinLayers.mesh(this) ?: return super.compile(pose, consumer, light, overlay, color)
		if (!mesh.isEmpty) mesh.write(pose, consumer, light, overlay, color)
	}

	private fun SkinMesh.write(pose: PoseStack.Pose, consumer: VertexConsumer, light: Int, overlay: Int, color: Int) {
		val matrix = pose.pose()
		val cullsWalls = RenderSystem.getProjectionType() == ProjectionType.PERSPECTIVE
		if (cullsWalls) matrix.invert(inverse).transformPosition(camera.zero())
		var direction: SkinDirection? = null
		for (quad in 0 until quadCount) {
			val start = quad * SkinMesh.QUAD_SIZE
			val facing = directions[quad]
			if (cullsWalls && quad >= faceCount && !facesCamera(facing, vertices[start + facing.axis])) continue
			if (facing != direction) {
				direction = facing
				pose.transformNormal(facing.component(0), facing.component(1), facing.component(2), normal)
			}
			for (offset in start until start + SkinMesh.QUAD_SIZE step SkinMesh.VERTEX_SIZE) {
				matrix.transformPosition(vertices[offset], vertices[offset + 1], vertices[offset + 2], position)
				consumer.addVertex(
					position.x,
					position.y,
					position.z,
					color,
					vertices[offset + 3],
					vertices[offset + 4],
					overlay,
					light,
					normal.x,
					normal.y,
					normal.z,
				)
			}
		}
	}

	private fun facesCamera(direction: SkinDirection, plane: Float): Boolean =
		(camera[direction.axis] - plane) * direction.sign > 0

	companion object {
		private val inverse = Matrix4f()
		private val camera = Vector3f()
		private val position = Vector3f()
		private val normal = Vector3f()

		fun replacing(cube: ModelPart.Cube): ModelPart.Cube =
			SkinBox.entries.firstOrNull { it.describes(cube) }?.let(::SkinLayerCube) ?: cube

		private fun SkinBox.describes(cube: ModelPart.Cube): Boolean {
			if (cube.polygons.size != Direction.entries.size) return false
			if (cube.minX != x.toFloat() || cube.minY != y.toFloat() || cube.minZ != z.toFloat()) return false
			if (cube.maxX != (x + width).toFloat() || cube.maxY != (y + height).toFloat()) return false
			if (cube.maxZ != (z + depth).toFloat()) return false
			val vertices = cube.polygons.flatMap { it.vertices().asList() }
			val expected = SkinLayerCube(this).polygons.flatMap { it.vertices().asList() }
			return vertices == expected
		}
	}
}
