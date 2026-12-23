package com.github.conditioner.artemis.platform.minecraft12110

import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.vertex.VertexConsumer
import kotlin.math.ceil
import kotlin.math.floor
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.render.TextureSetup
import net.minecraft.client.gui.render.state.GuiElementRenderState
import net.minecraft.client.renderer.RenderPipelines
import org.joml.Matrix3x2f
import org.joml.Vector2f

internal class TriangleRenderState(
	private val pose: Matrix3x2f,
	first: Vector2f,
	second: Vector2f,
	third: Vector2f,
	private val color: Int,
	private val scissor: ScreenRectangle?,
) : GuiElementRenderState {
	private val corners = frontFacing(first, second, third)
	private val bounds = enclosing(corners).transformMaxBounds(pose).let { if (scissor == null) it else scissor.intersection(it) }

	override fun buildVertices(consumer: VertexConsumer) {
		for (corner in corners + corners.last()) consumer.addVertexWith2DPose(pose, corner.x, corner.y).setColor(color)
	}

	override fun pipeline(): RenderPipeline = RenderPipelines.GUI

	override fun textureSetup(): TextureSetup = TextureSetup.noTexture()

	override fun scissorArea(): ScreenRectangle? = scissor

	override fun bounds(): ScreenRectangle? = bounds

	private companion object {
		fun frontFacing(first: Vector2f, second: Vector2f, third: Vector2f): List<Vector2f> {
			val cross = (second.x - first.x) * (third.y - first.y) - (second.y - first.y) * (third.x - first.x)
			return if (cross > 0f) listOf(first, third, second) else listOf(first, second, third)
		}

		fun enclosing(corners: List<Vector2f>): ScreenRectangle {
			val left = floor(corners.minOf { it.x }).toInt()
			val top = floor(corners.minOf { it.y }).toInt()
			val right = ceil(corners.maxOf { it.x }).toInt()
			val bottom = ceil(corners.maxOf { it.y }).toInt()
			return ScreenRectangle(left, top, right - left, bottom - top)
		}
	}
}
