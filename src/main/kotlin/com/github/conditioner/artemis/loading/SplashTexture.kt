package com.github.conditioner.artemis.loading

import javax.imageio.ImageIO
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GLContext

/** Bundled PNG texture, created and released only on the splash render thread. */
internal class SplashTexture private constructor(private var texture: Int) {
	fun bind() {
		GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture)
	}

	fun draw(x: Double, y: Double, width: Double, height: Double) {
		GL11.glColor4f(1f, 1f, 1f, 1f)
		GL11.glEnable(GL11.GL_TEXTURE_2D)
		bind()
		GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE)
		GL11.glBegin(GL11.GL_QUADS)
		GL11.glTexCoord2d(0.0, 0.0)
		GL11.glVertex2d(x, y)
		GL11.glTexCoord2d(1.0, 0.0)
		GL11.glVertex2d(x + width, y)
		GL11.glTexCoord2d(1.0, 1.0)
		GL11.glVertex2d(x + width, y + height)
		GL11.glTexCoord2d(0.0, 1.0)
		GL11.glVertex2d(x, y + height)
		GL11.glEnd()
		GL11.glDisable(GL11.GL_TEXTURE_2D)
	}

	fun close() {
		if (texture != 0) {
			GL11.glDeleteTextures(texture)
			texture = 0
		}
	}

	companion object {
		fun load(resource: String, width: Int? = null, height: Int? = null, white: Boolean = false): SplashTexture {
			val image =
				checkNotNull(SplashTexture::class.java.getResourceAsStream(resource)).use {
					checkNotNull(ImageIO.read(it))
				}
			check((width == null || image.width == width) && (height == null || image.height == height))
			val pixels = BufferUtils.createByteBuffer(image.width * image.height * 4)
			for (y in 0 until image.height) {
				for (x in 0 until image.width) {
					val pixel = image.getRGB(x, y)
					pixels.put(if (white) 255.toByte() else (pixel ushr 16).toByte())
					pixels.put(if (white) 255.toByte() else (pixel ushr 8).toByte())
					pixels.put(if (white) 255.toByte() else pixel.toByte())
					pixels.put((pixel ushr 24).toByte())
				}
			}
			pixels.flip()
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
					GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, image.width, image.height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels)
				} finally {
					GL11.glPopClientAttrib()
					if (pbo) GL15.glBindBuffer(0x88EC, unpackBuffer)
				}
				return SplashTexture(texture)
			} catch (failure: Throwable) {
				GL11.glDeleteTextures(texture)
				throw failure
			} finally {
				GL11.glBindTexture(GL11.GL_TEXTURE_2D, binding)
			}
		}
	}
}
