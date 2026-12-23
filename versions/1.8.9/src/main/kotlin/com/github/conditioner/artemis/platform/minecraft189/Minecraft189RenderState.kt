package com.github.conditioner.artemis.platform.minecraft189

import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL14

internal class Minecraft189RenderState : AutoCloseable {
	private val saved = if (sharing) null else SavedGlState()

	init {
		if (sharing) {
			Minecraft189Shapes.flush()
			baseline()
		}
		GlStateManager.pushMatrix()
	}

	override fun close() {
		GlStateManager.popMatrix()
		saved?.restore()
	}

	companion object {
		var sharing = false
			private set

		fun shared(draw: () -> Unit) {
			if (sharing) {
				draw()
				return
			}
			Minecraft189RenderState().use {
				sharing = true
				try {
					draw()
				} finally {
					Minecraft189Shapes.flush()
					sharing = false
				}
			}
		}

		private fun baseline() {
			GlStateManager.enableTexture2D()
			GlStateManager.enableBlend()
			GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
			GlStateManager.color(1f, 1f, 1f, 1f)
		}
	}
}

private class SavedGlState {
	private val blend = GL11.glIsEnabled(GL11.GL_BLEND)
	private val texture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
	private val lighting = GL11.glIsEnabled(GL11.GL_LIGHTING)
	private val depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST)
	private val alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST)
	private val cull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
	private val rescale = GL11.glIsEnabled(GL12_RESCALE_NORMAL)
	private val colorMaterial = GL11.glIsEnabled(GL11.GL_COLOR_MATERIAL)
	private val sourceRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB)
	private val destRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB)
	private val sourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA)
	private val destAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA)
	private val shade = GL11.glGetInteger(GL11.GL_SHADE_MODEL)
	private val depthFunction = GL11.glGetInteger(GL11.GL_DEPTH_FUNC)
	private val depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK)
	private val alphaFunction = GL11.glGetInteger(GL11.GL_ALPHA_TEST_FUNC)
	private val alphaReference = GL11.glGetFloat(GL11.GL_ALPHA_TEST_REF)
	private val activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE)
	private val boundTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)
	private val color = BufferUtils.createFloatBuffer(16)

	init {
		GL11.glGetFloat(GL11.GL_CURRENT_COLOR, color)
	}

	fun restore() {
		if (blend) GlStateManager.enableBlend() else GlStateManager.disableBlend()
		GlStateManager.tryBlendFuncSeparate(sourceRgb, destRgb, sourceAlpha, destAlpha)
		GlStateManager.setActiveTexture(activeTexture)
		GlStateManager.bindTexture(boundTexture)
		if (texture) GlStateManager.enableTexture2D() else GlStateManager.disableTexture2D()
		if (lighting) GlStateManager.enableLighting() else GlStateManager.disableLighting()
		if (depth) GlStateManager.enableDepth() else GlStateManager.disableDepth()
		GlStateManager.depthFunc(depthFunction)
		GlStateManager.depthMask(depthMask)
		if (alpha) GlStateManager.enableAlpha() else GlStateManager.disableAlpha()
		GlStateManager.alphaFunc(alphaFunction, alphaReference)
		if (cull) GlStateManager.enableCull() else GlStateManager.disableCull()
		if (rescale) GlStateManager.enableRescaleNormal() else GlStateManager.disableRescaleNormal()
		if (colorMaterial) GlStateManager.enableColorMaterial()
		else GlStateManager.disableColorMaterial()
		GlStateManager.shadeModel(shade)
		GlStateManager.resetColor()
		GlStateManager.color(color.get(0), color.get(1), color.get(2), color.get(3))
	}

	companion object {
		private const val GL12_RESCALE_NORMAL = 32826
	}
}
