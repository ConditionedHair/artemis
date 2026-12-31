package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudFrame
import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudMesh
import com.github.conditioner.artemis.mod.impl.volumetricclouds.CloudShader
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GL20

internal class CloudPass {
	private val puffs = CloudProgram(CloudShader.PUFF_VERTEX, CloudShader.PUFF_FRAGMENT)
	private val screen = CloudProgram(CloudShader.SCREEN_VERTEX, CloudShader.SCREEN_FRAGMENT)
	private var surface: CloudSurface? = null

	fun draw(frame: CloudFrame<Int>) {
		if (frame.draws.isEmpty()) return
		val minecraft = Minecraft.getMinecraft()
		val target = GL11.glGetInteger(FRAMEBUFFER_BINDING)
		Minecraft189RenderState().use {
			val clouds = surfaceFor(minecraft.displayWidth, minecraft.displayHeight)
			if (clouds.isComplete) {
				OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, target)
				clouds.copyDepth()
				clouds.bind()
				drawPuffs(frame)
			}
			OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, target)
			if (clouds.isComplete) drawScreen(clouds, frame.opacity)
			GL20.glUseProgram(0)
		}
	}

	private fun surfaceFor(width: Int, height: Int): CloudSurface {
		surface?.let {
			if (it.width == width && it.height == height) return it
			it.release()
		}
		return CloudSurface(width, height).also { surface = it }
	}

	private fun drawPuffs(frame: CloudFrame<Int>) {
		GlStateManager.enableBlend()
		GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
		GlStateManager.disableAlpha()
		GlStateManager.enableDepth()
		GlStateManager.depthFunc(GL11.GL_LEQUAL)
		GlStateManager.depthMask(false)
		GlStateManager.enableCull()
		GlStateManager.clearColor(0f, 0f, 0f, 0f)
		GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT)
		puffs.use()
		puffs.vectors("frame", frame.uniforms)
		GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY)
		GL11.glEnableClientState(GL11.GL_COLOR_ARRAY)
		for (draw in frame.draws) {
			puffs.vectors("placement", draw.placement)
			GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, draw.buffer)
			GL11.glVertexPointer(3, GL11.GL_FLOAT, CloudMesh.VERTEX_BYTES, 0L)
			GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, CloudMesh.VERTEX_BYTES, CloudMesh.SHAPE_OFFSET.toLong())
			GL11.glDrawArrays(GL11.GL_QUADS, draw.firstVertex, draw.vertexCount)
		}
		GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0)
		GL11.glDisableClientState(GL11.GL_COLOR_ARRAY)
		GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY)
	}

	private fun drawScreen(clouds: CloudSurface, opacity: Float) {
		GlStateManager.enableBlend()
		GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA)
		GlStateManager.disableDepth()
		GlStateManager.bindTexture(clouds.color)
		screen.use()
		screen.sampler("CloudColor", 0)
		screen.vectors("surface", floatArrayOf(1f / clouds.width, 1f / clouds.height, opacity, 0f))
		GL11.glBegin(GL11.GL_TRIANGLES)
		GL11.glVertex2f(-1f, -1f)
		GL11.glVertex2f(3f, -1f)
		GL11.glVertex2f(-1f, 3f)
		GL11.glEnd()
	}

	private companion object {
		const val FRAMEBUFFER_BINDING = 36006
	}
}
