package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.loading.SplashTexture
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GLContext

/** GPU texture owned by the startup renderer and confined to its render thread. */
internal class Lwjgl2SplashTexture private constructor(private val texture: Int) {
	fun bind() = GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture)

	fun close() = GL11.glDeleteTextures(texture)

	companion object {
		fun upload(pixels: SplashTexture.Pixels): Lwjgl2SplashTexture {
			val capabilities = GLContext.getCapabilities()
			val pbo = capabilities.OpenGL21 || capabilities.GL_ARB_pixel_buffer_object
			val unpackBuffer = if (pbo) GL11.glGetInteger(0x88EF) else 0
			val binding = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)
			val texture = GL11.glGenTextures()
			try {
				GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture)
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
				GL11.glPushClientAttrib(GL11.GL_CLIENT_PIXEL_STORE_BIT)
				try {
					if (pbo) GL15.glBindBuffer(0x88EC, 0)
					GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1)
					GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0)
					GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0)
					GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0)
					GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, pixels.width, pixels.height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels.rgba)
				} finally {
					GL11.glPopClientAttrib()
					if (pbo) GL15.glBindBuffer(0x88EC, unpackBuffer)
				}
				return Lwjgl2SplashTexture(texture)
			} catch (failure: Throwable) {
				GL11.glDeleteTextures(texture)
				throw failure
			} finally {
				GL11.glBindTexture(GL11.GL_TEXTURE_2D, binding)
			}
		}
	}
}
