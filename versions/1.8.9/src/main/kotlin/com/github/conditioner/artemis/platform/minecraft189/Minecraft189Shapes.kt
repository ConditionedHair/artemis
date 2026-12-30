package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.ui.render.ShapeMesh
import java.awt.Color
import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import org.lwjgl.opengl.GL11

internal object Minecraft189Shapes : ShapeMesh() {
	private val buffer
		get() = Tessellator.getInstance().worldRenderer
	private var collecting = false
	private var red = 0
	private var green = 0
	private var blue = 0
	private var alpha = 0

	fun paint(color: Color, add: ShapeMesh.() -> Unit) {
		if (Minecraft189RenderState.sharing) {
			collect(color, add)
			return
		}
		Minecraft189RenderState().use {
			try {
				collect(color, add)
			} finally {
				flush()
			}
		}
	}

	fun flush() {
		if (!collecting) return
		collecting = false
		GlStateManager.enableBlend()
		GlStateManager.disableTexture2D()
		GlStateManager.disableCull()
		GlStateManager.disableAlpha()
		GlStateManager.shadeModel(GL11.GL_SMOOTH)
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
		GlStateManager.color(1f, 1f, 1f, 1f)
		Tessellator.getInstance().draw()
	}

	override val pixel: Double
		get() = 1.0 / ScaledResolution(Minecraft.getMinecraft()).scaleFactor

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
		vertex(ax, ay, aCover)
		vertex(bx, by, bCover)
		vertex(cx, cy, cCover)
	}

	private fun collect(color: Color, add: ShapeMesh.() -> Unit) {
		red = color.red
		green = color.green
		blue = color.blue
		alpha = color.alpha
		if (!collecting) {
			buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR)
			collecting = true
		}
		add()
	}

	private fun vertex(x: Double, y: Double, cover: Double) =
		buffer.pos(x, y, 0.0).color(red, green, blue, (alpha * cover).roundToInt()).endVertex()
}
