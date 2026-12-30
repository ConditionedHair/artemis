package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.ui.render.ShapeMesh
import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.vertex.VertexConsumer
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.render.TextureSetup
import net.minecraft.client.gui.render.state.GuiElementRenderState
import net.minecraft.client.renderer.RenderPipelines
import org.joml.Matrix3x2f

internal class ShapeBatchRenderState(
	private val pose: Matrix3x2f,
	private val scissor: ScreenRectangle?,
	override val pixel: Double,
) : ShapeMesh(), GuiElementRenderState {
	var color = 0

	private var points = FloatArray(FIRST_CAPACITY * 2)
	private var colors = IntArray(FIRST_CAPACITY)
	private var count = 0
	private var left = Float.POSITIVE_INFINITY
	private var top = Float.POSITIVE_INFINITY
	private var right = Float.NEGATIVE_INFINITY
	private var bottom = Float.NEGATIVE_INFINITY

	private val bounds by lazy(LazyThreadSafetyMode.NONE) {
		val x = floor(left).toInt()
		val y = floor(top).toInt()
		val area = ScreenRectangle(x, y, ceil(right).toInt() - x, ceil(bottom).toInt() - y).transformMaxBounds(pose)
		if (scissor == null) area else scissor.intersection(area)
	}

	override fun vertices(
		ax: Double,
		ay: Double,
		aCover: Double,
		bx: Double,
		by: Double,
		bCover: Double,
		cx: Double,
		cy: Double,
		cCover: Double,
	) {
		val clockwise = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax) > 0.0
		vertex(ax, ay, aCover)
		if (clockwise) {
			vertex(cx, cy, cCover)
			vertex(bx, by, bCover)
			vertex(bx, by, bCover)
		} else {
			vertex(bx, by, bCover)
			vertex(cx, cy, cCover)
			vertex(cx, cy, cCover)
		}
	}

	override fun rectangle(x: Double, y: Double, width: Double, height: Double) {
		vertex(x, y)
		vertex(x, y + height)
		vertex(x + width, y + height)
		vertex(x + width, y)
	}

	private fun vertex(x: Double, y: Double, cover: Double = 1.0) {
		if (count == colors.size) {
			points = points.copyOf(points.size * 2)
			colors = colors.copyOf(colors.size * 2)
		}
		val across = x.toFloat()
		val down = y.toFloat()
		points[count * 2] = across
		points[count * 2 + 1] = down
		colors[count++] = (((color ushr 24) * cover).roundToInt() shl 24) or (color and 0xffffff)
		left = minOf(left, across)
		top = minOf(top, down)
		right = maxOf(right, across)
		bottom = maxOf(bottom, down)
	}

	override fun buildVertices(consumer: VertexConsumer) {
		for (index in 0 until count) {
			consumer.addVertexWith2DPose(pose, points[index * 2], points[index * 2 + 1]).setColor(colors[index])
		}
	}

	override fun pipeline(): RenderPipeline = RenderPipelines.GUI

	override fun textureSetup(): TextureSetup = TextureSetup.noTexture()

	override fun scissorArea(): ScreenRectangle? = scissor

	override fun bounds(): ScreenRectangle? = bounds

	private companion object {
		const val FIRST_CAPACITY = 256
	}
}
