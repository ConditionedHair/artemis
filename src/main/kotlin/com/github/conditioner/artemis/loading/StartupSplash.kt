package com.github.conditioner.artemis.loading

import java.nio.ByteBuffer
import javax.imageio.ImageIO
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.ARBFramebufferObject
import org.lwjgl.opengl.Display
import org.lwjgl.opengl.EXTFramebufferObject
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GLContext

/** Early, render-thread-only splash. No Minecraft, resource-pack or Artemis UI dependencies. */
object StartupSplash {
	private var progress: StartupProgress? = null
	private var lastFrame = Long.MIN_VALUE
	private var font: SplashFont? = null
	private var failed = false
	private val light = System.getProperty("artemis.splash.theme") == "light"
	private val reducedMotion = java.lang.Boolean.getBoolean("artemis.splash.reducedMotion")

	@JvmStatic
	fun stage(milestone: Int) {
		if (milestone == 0 && progress == null && !failed) {
			progress = StartupProgress(System.nanoTime())
		}
		val current = progress ?: return
		current.advance(milestone, System.nanoTime())
		render(force = true)
	}

	@JvmStatic
	fun pulse() {
		if (progress != null && !failed) render(force = false)
	}

	@JvmStatic
	fun finish() {
		val current = progress ?: return
		try {
			current.finish()
			render(force = true)
		} finally {
			progress = null
			font?.close()
			font = null
		}
	}

	private fun render(force: Boolean) {
		if (failed || !Display.isCreated()) return
		val now = System.nanoTime()
		if (!force && lastFrame != Long.MIN_VALUE && now - lastFrame < 16_666_667) return
		lastFrame = now
		try {
			withDisplayState {
				val activeFont = font ?: SplashFont().also { font = it }
				draw(checkNotNull(progress), activeFont, now)
			}
			Display.update()
		} catch (failure: Exception) {
			// A cosmetic startup feature must not prevent the client from starting.
			failed = true
			System.err.println("[Artemis] Startup splash disabled: $failure")
		}
	}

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

	private fun draw(current: StartupProgress, font: SplashFont, now: Long) {
		val background = if (light) 0xf4f3ef else 0x151617
		val ink = if (light) 0x292a2b else 0xedece8
		val muted = if (light) 0x6e706b else 0x92938f
		val rule = if (light) 0xd7d8d2 else 0x343638
		val accent = if (light) 0x7f77dd else 0xafa9ec
		color(background)
		GL11.glClearColor((background shr 16 and 255) / 255f, (background shr 8 and 255) / 255f, (background and 255) / 255f, 1f)
		GL11.glClear(GL11.GL_COLOR_BUFFER_BIT)
		val scale = minOf(Display.getWidth() / 960.0, Display.getHeight() / 600.0)
		GL11.glTranslated((Display.getWidth() - 960 * scale) / 2, (Display.getHeight() - 600 * scale) / 2, 0.0)
		GL11.glScaled(scale, scale, 1.0)
		font.draw("Artemis client", 42.0, 43.0, 12.0, muted)
		font.draw("Minecraft 1.8.9", 918.0, 43.0, 12.0, muted, align = 1.0)
		arc(480.0, 234.0, 64.0, 1.0, rule)
		line(402.0, 234.0, 410.0, 234.0, rule)
		line(550.0, 234.0, 558.0, 234.0, rule)
		line(480.0, 156.0, 480.0, 164.0, rule)
		line(480.0, 304.0, 480.0, 312.0, rule)
		GL11.glPushMatrix()
		GL11.glTranslated(480.0, 234.0, 0.0)
		GL11.glRotated(-.46 * 180 / PI, 0.0, 0.0, 1.0)
		circle(0.0, 0.0, 34.0, ink)
		circle(15.0, -8.0, 32.0, background)
		GL11.glPopMatrix()
		val fraction = current.displayedFraction(now, reducedMotion)
		arc(480.0, 234.0, 64.0, fraction, accent)
		if (!current.complete) {
			val angle = -PI / 2 + fraction * PI * 2
			circle(480 + cos(angle) * 64, 234 + sin(angle) * 64, 3.0, accent)
		}
		font.draw("artemis", 480.0, 354.0, 35.0, ink, align = .5, spacing = 8.0)
		line(300.0, 425.0, 660.0, 425.0, rule, 2.0)
		line(300.0, 425.0, 300 + 360 * fraction, 425.0, accent, 2.0)
		font.draw(current.label, 300.0, 455.0, 12.0, muted)
		font.draw("${(fraction * 100).roundToInt()}%", 660.0, 455.0, 12.0, muted, align = 1.0)
		font.draw("A little closer to your world.", 480.0, 554.0, 12.0, muted, align = .5)
	}

	private fun color(rgb: Int) {
		GL11.glColor4f((rgb shr 16 and 255) / 255f, (rgb shr 8 and 255) / 255f, (rgb and 255) / 255f, 1f)
	}

	private fun line(x1: Double, y1: Double, x2: Double, y2: Double, rgb: Int, thickness: Double = 1.0) {
		color(rgb)
		GL11.glBegin(GL11.GL_QUADS)
		if (y1 == y2) {
			GL11.glVertex2d(x1, y1 - thickness / 2)
			GL11.glVertex2d(x2, y2 - thickness / 2)
			GL11.glVertex2d(x2, y2 + thickness / 2)
			GL11.glVertex2d(x1, y1 + thickness / 2)
		} else {
			GL11.glVertex2d(x1 - thickness / 2, y1)
			GL11.glVertex2d(x1 + thickness / 2, y1)
			GL11.glVertex2d(x2 + thickness / 2, y2)
			GL11.glVertex2d(x2 - thickness / 2, y2)
		}
		GL11.glEnd()
	}

	private fun circle(x: Double, y: Double, radius: Double, rgb: Int) {
		color(rgb)
		GL11.glBegin(GL11.GL_TRIANGLE_FAN)
		GL11.glVertex2d(x, y)
		for (step in 0..128) {
			val angle = step * PI / 64
			GL11.glVertex2d(x + cos(angle) * radius, y + sin(angle) * radius)
		}
		GL11.glEnd()
	}

	private fun arc(x: Double, y: Double, radius: Double, fraction: Double, rgb: Int) {
		color(rgb)
		GL11.glBegin(GL11.GL_TRIANGLE_STRIP)
		val steps = (fraction * 192).roundToInt().coerceAtLeast(1)
		for (step in 0..steps) {
			val angle = -PI / 2 + step.toDouble() / steps * PI * 2 * fraction
			for (r in doubleArrayOf(radius - .65, radius + .65)) {
				GL11.glVertex2d(x + cos(angle) * r, y + sin(angle) * r)
			}
		}
		GL11.glEnd()
	}

	/** Private bundled atlas: no resource-pack dependency or desktop font initialisation. */
	private class SplashFont {
		private val widths =
			checkNotNull(StartupSplash::class.java.getResourceAsStream("/startup-font-widths.txt"))
				.bufferedReader(Charsets.US_ASCII)
				.use { it.readText().trim().split(' ').map(String::toInt).toIntArray() }
		private val texture: Int

		init {
			val image =
				checkNotNull(StartupSplash::class.java.getResourceAsStream("/startup-font.png")).use {
					checkNotNull(ImageIO.read(it))
				}
			check(image.width == 1024 && image.height == 512 && widths.size == 95)
			val pixels: ByteBuffer = BufferUtils.createByteBuffer(1024 * 512 * 4)
			for (y in 0 until 512) {
				for (x in 0 until 1024) {
					val pixel = image.getRGB(x, y)
					pixels.put(255.toByte()).put(255.toByte()).put(255.toByte()).put((pixel ushr 24).toByte())
				}
			}
			pixels.flip()
			texture = GL11.glGenTextures()
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture)
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
			GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
			val capabilities = GLContext.getCapabilities()
			val pbo = capabilities.OpenGL21 || capabilities.GL_ARB_pixel_buffer_object
			val unpackBuffer = if (pbo) GL11.glGetInteger(0x88EF) else 0
			GL11.glPushClientAttrib(GL11.GL_CLIENT_PIXEL_STORE_BIT)
			try {
				if (pbo) GL15.glBindBuffer(0x88EC, 0)
				GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1)
				GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0)
				GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0)
				GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0)
				GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, 1024, 512, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, pixels)
			} finally {
				GL11.glPopClientAttrib()
				if (pbo) GL15.glBindBuffer(0x88EC, unpackBuffer)
			}
		}

		fun draw(value: String, x: Double, baseline: Double, size: Double, rgb: Int, align: Double = 0.0, spacing: Double = 0.0) {
			val scale = size / 52
			val width = value.sumOf { widths[it.code - 32] } * scale + (value.length - 1) * spacing
			var left = x - width * align
			color(rgb)
			GL11.glEnable(GL11.GL_TEXTURE_2D)
			GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture)
			GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE)
			GL11.glBegin(GL11.GL_QUADS)
			for (character in value) {
				val index = character.code - 32
				val u = index % 16 * 64 / 1024.0
				val v = index / 16 * 80 / 512.0
				val top = baseline - 58 * scale
				GL11.glTexCoord2d(u, v)
				GL11.glVertex2d(left - 2 * scale, top)
				val cellWidth = widths[index] + 4
				GL11.glTexCoord2d(u + cellWidth / 1024.0, v)
				GL11.glVertex2d(left + (cellWidth - 2) * scale, top)
				GL11.glTexCoord2d(u + cellWidth / 1024.0, v + 80 / 512.0)
				GL11.glVertex2d(left + (cellWidth - 2) * scale, top + 80 * scale)
				GL11.glTexCoord2d(u, v + 80 / 512.0)
				GL11.glVertex2d(left - 2 * scale, top + 80 * scale)
				left += widths[index] * scale + spacing
			}
			GL11.glEnd()
			GL11.glDisable(GL11.GL_TEXTURE_2D)
		}

		fun close() {
			GL11.glDeleteTextures(texture)
		}
	}
}
