package com.github.conditioner.artemis.platform.minecraft189

import java.nio.ByteBuffer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL14

internal class CloudSurface(val width: Int, val height: Int) {
	val color = texture(GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE)
	private val depth = texture(GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT)
	private val framebuffer = OpenGlHelper.glGenFramebuffers()

	val isComplete: Boolean

	init {
		bind()
		attach(OpenGlHelper.GL_COLOR_ATTACHMENT0, color)
		attach(OpenGlHelper.GL_DEPTH_ATTACHMENT, depth)
		isComplete =
			OpenGlHelper.glCheckFramebufferStatus(OpenGlHelper.GL_FRAMEBUFFER) == OpenGlHelper.GL_FRAMEBUFFER_COMPLETE
	}

	fun bind() = OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebuffer)

	fun copyDepth() {
		GlStateManager.bindTexture(depth)
		GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height)
	}

	fun release() {
		OpenGlHelper.glDeleteFramebuffers(framebuffer)
		GlStateManager.deleteTexture(color)
		GlStateManager.deleteTexture(depth)
	}

	private fun attach(attachment: Int, texture: Int) =
		OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, texture, 0)

	private fun texture(internalFormat: Int, format: Int, type: Int): Int {
		val texture = GlStateManager.generateTexture()
		GlStateManager.bindTexture(texture)
		GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, width, height, 0, format, type, null as ByteBuffer?)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
		GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
		return texture
	}
}
