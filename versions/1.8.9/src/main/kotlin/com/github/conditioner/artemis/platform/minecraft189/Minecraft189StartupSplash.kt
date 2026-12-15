package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.loading.SplashFrame
import com.github.conditioner.artemis.loading.SplashTexture
import com.github.conditioner.artemis.loading.StartupSplash
import com.github.conditioner.artemis.platform.GameVersion
import org.lwjgl.opengl.ARBFramebufferObject
import org.lwjgl.opengl.Display
import org.lwjgl.opengl.EXTFramebufferObject
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GLContext

/** Static entry points for the 1.8.9 startup hooks. */
object Minecraft189StartupSplash {
	private val splash = StartupSplash(Lwjgl2SplashRenderer(), "Minecraft ${GameVersion.ONE_EIGHT_NINE.versionString}")

	@JvmStatic
	fun stage(milestone: Int) = splash.stage(milestone)

	@JvmStatic
	fun pulse() = splash.pulse()

	@JvmStatic
	fun finish() = splash.finish()
}

private class Lwjgl2SplashRenderer : StartupSplash.Renderer {
	private val textures = mutableMapOf<SplashTexture, Lwjgl2SplashTexture>()

	override val ready: Boolean
		get() = Display.isCreated()

	override fun render(frame: SplashFrame) {
		withDisplayState {
			val background = frame.background
			GL11.glClearColor(red(background), green(background), blue(background), 1f)
			GL11.glClear(GL11.GL_COLOR_BUFFER_BIT)
			val scale = minOf(Display.getWidth() / SplashFrame.WIDTH, Display.getHeight() / SplashFrame.HEIGHT)
			GL11.glTranslated((Display.getWidth() - SplashFrame.WIDTH * scale) / 2, (Display.getHeight() - SplashFrame.HEIGHT * scale) / 2, 0.0)
			GL11.glScaled(scale, scale, 1.0)
			for (batch in frame.batches) draw(batch)
		}
		Display.update()
	}

	override fun release() {
		try {
			for (texture in textures.values) texture.close()
		} finally {
			textures.clear()
		}
	}

	private fun draw(batch: SplashFrame.Batch) {
		val texture = batch.texture?.let { asset -> textures.getOrPut(asset) { Lwjgl2SplashTexture.upload(asset.decode()) } }
		if (texture != null) {
			GL11.glEnable(GL11.GL_TEXTURE_2D)
			texture.bind()
			GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE)
		}
		GL11.glColor4f(red(batch.rgb), green(batch.rgb), blue(batch.rgb), 1f)
		GL11.glBegin(GL11.GL_QUADS)
		for (quad in batch.quads) {
			if (texture != null) GL11.glTexCoord2d(quad.u0, quad.v0)
			GL11.glVertex2d(quad.left, quad.top)
			if (texture != null) GL11.glTexCoord2d(quad.u1, quad.v0)
			GL11.glVertex2d(quad.right, quad.top)
			if (texture != null) GL11.glTexCoord2d(quad.u1, quad.v1)
			GL11.glVertex2d(quad.right, quad.bottom)
			if (texture != null) GL11.glTexCoord2d(quad.u0, quad.v1)
			GL11.glVertex2d(quad.left, quad.bottom)
		}
		GL11.glEnd()
		if (texture != null) GL11.glDisable(GL11.GL_TEXTURE_2D)
	}

	private fun red(rgb: Int) = (rgb shr 16 and 255) / 255f

	private fun green(rgb: Int) = (rgb shr 8 and 255) / 255f

	private fun blue(rgb: Int) = (rgb and 255) / 255f

	/** Raw GL save/restore deliberately leaves Minecraft's state caches untouched. */
	private inline fun withDisplayState(draw: () -> Unit) {
		val capabilities = GLContext.getCapabilities()
		val arb = capabilities.OpenGL30 || capabilities.GL_ARB_framebuffer_object
		val ext = !arb && capabilities.GL_EXT_framebuffer_object
		val drawFramebuffer =
			when {
				arb -> GL11.glGetInteger(ARBFramebufferObject.GL_DRAW_FRAMEBUFFER_BINDING)
				ext -> GL11.glGetInteger(EXTFramebufferObject.GL_FRAMEBUFFER_BINDING_EXT)
				else -> 0
			}
		if (arb) ARBFramebufferObject.glBindFramebuffer(ARBFramebufferObject.GL_DRAW_FRAMEBUFFER, 0)
		if (ext) EXTFramebufferObject.glBindFramebufferEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, 0)
		val matrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE)
		val activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE)
		val program = if (capabilities.OpenGL20) GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) else 0
		GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS)
		GL11.glMatrixMode(GL11.GL_PROJECTION)
		GL11.glPushMatrix()
		GL11.glMatrixMode(GL11.GL_MODELVIEW)
		GL11.glPushMatrix()
		GL13.glActiveTexture(GL13.GL_TEXTURE0)
		GL11.glMatrixMode(GL11.GL_TEXTURE)
		GL11.glPushMatrix()
		GL11.glLoadIdentity()
		GL11.glMatrixMode(GL11.GL_MODELVIEW)
		try {
			if (capabilities.OpenGL20) GL20.glUseProgram(0)
			GL13.glActiveTexture(GL13.GL_TEXTURE1)
			GL11.glDisable(GL11.GL_TEXTURE_2D)
			GL13.glActiveTexture(GL13.GL_TEXTURE0)
			GL11.glDisable(GL11.GL_TEXTURE_2D)
			GL11.glDisable(GL11.GL_TEXTURE_GEN_S)
			GL11.glDisable(GL11.GL_TEXTURE_GEN_T)
			GL11.glDisable(GL11.GL_DEPTH_TEST)
			GL11.glDisable(GL11.GL_ALPHA_TEST)
			GL11.glDisable(GL11.GL_LIGHTING)
			GL11.glDisable(GL11.GL_FOG)
			GL11.glDisable(GL11.GL_CULL_FACE)
			GL11.glDisable(GL11.GL_SCISSOR_TEST)
			GL11.glDisable(GL11.GL_STENCIL_TEST)
			GL11.glEnable(GL11.GL_BLEND)
			GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
			GL11.glColorMask(true, true, true, true)
			GL11.glDepthMask(false)
			GL11.glPolygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_FILL)
			GL11.glDrawBuffer(GL11.GL_BACK)
			GL11.glViewport(0, 0, Display.getWidth(), Display.getHeight())
			GL11.glMatrixMode(GL11.GL_PROJECTION)
			GL11.glLoadIdentity()
			GL11.glOrtho(0.0, Display.getWidth().toDouble(), Display.getHeight().toDouble(), 0.0, -1.0, 1.0)
			GL11.glMatrixMode(GL11.GL_MODELVIEW)
			GL11.glLoadIdentity()
			draw()
		} finally {
			GL13.glActiveTexture(GL13.GL_TEXTURE0)
			GL11.glMatrixMode(GL11.GL_TEXTURE)
			GL11.glPopMatrix()
			GL11.glMatrixMode(GL11.GL_MODELVIEW)
			GL11.glPopMatrix()
			GL11.glMatrixMode(GL11.GL_PROJECTION)
			GL11.glPopMatrix()
			GL11.glMatrixMode(matrixMode)
			GL11.glPopAttrib()
			GL13.glActiveTexture(activeTexture)
			if (capabilities.OpenGL20) GL20.glUseProgram(program)
			if (arb) ARBFramebufferObject.glBindFramebuffer(ARBFramebufferObject.GL_DRAW_FRAMEBUFFER, drawFramebuffer)
			if (ext) EXTFramebufferObject.glBindFramebufferEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, drawFramebuffer)
		}
	}
}
