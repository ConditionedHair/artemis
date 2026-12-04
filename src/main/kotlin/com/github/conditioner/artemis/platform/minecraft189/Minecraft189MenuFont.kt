package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.resource.ImageResources
import com.github.conditioner.artemis.ui.render.FontRenderer
import java.awt.Color
import kotlin.math.ceil
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.DynamicTexture
import net.minecraft.util.ResourceLocation
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL14
import org.lwjgl.opengl.GL20
import org.lwjgl.opengl.GLContext

/** The splash's private atlas, never a desktop font or a resource-pack font. */
internal class Minecraft189MenuFont : FontRenderer() {
	private val fallback = Minecraft189FontRenderer()

	override val fontHeight: Int = 12

	override fun getStringWidth(text: String): Int = MenuFontMetrics.width(text)

	override fun drawString(
		text: String,
		x: Double,
		y: Double,
		scaleX: Double,
		scaleY: Double,
		color: Color,
	) {
		if (text.isEmpty() || scaleX == 0.0 || scaleY == 0.0) return
		val minecraft = Minecraft.getMinecraft()
		val location = ImageResources.getResource("startup-font.png") as ResourceLocation
		// getTexture does not load a missing resource. Do not bind the fallback resource-pack
		// location before ImageResources has uploaded our private DynamicTexture.
		val texture = minecraft.textureManager.getTexture(location) as? DynamicTexture
		if (texture == null) {
			fallback.drawString(text, x, y, scaleX, scaleY, color)
			return
		}
		Minecraft189RenderState().use {
			val shaders = GLContext.getCapabilities().OpenGL20
			val program = if (shaders) GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) else 0
			// Only native setters inside this scope: Minecraft's caches remain untouched.
			// Texture attributes include active units, bindings and texture environment.
			GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS)
			try {
				if (shaders) GL20.glUseProgram(0)
				GL13.glActiveTexture(GL13.GL_TEXTURE1)
				GL11.glDisable(GL11.GL_TEXTURE_2D)
				GL13.glActiveTexture(GL13.GL_TEXTURE0)
				GL11.glEnable(GL11.GL_TEXTURE_2D)
				GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture.glTextureId)
				// This texture belongs only to the bundled menu font, not the game's atlas.
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
				GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE)
				GL11.glEnable(GL11.GL_BLEND)
				GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
				GL11.glDisable(GL11.GL_ALPHA_TEST)
				GL11.glDisable(GL11.GL_LIGHTING)
				GL11.glDisable(GL11.GL_DEPTH_TEST)
				GL11.glDisable(GL11.GL_CULL_FACE)
				GL11.glTranslated(x, y, 0.0)
				GL11.glScaled(scaleX, scaleY, 1.0)
				setColor(color)
				var left = 0.0
				GL11.glBegin(GL11.GL_QUADS)
				try {
					MenuFontMetrics.glyphs(text) { index, formatting ->
						setColor(MenuFontMetrics.color(formatting, color))
						val u = index % 16 * 64 / 1024.0
						val v = index / 16 * 80 / 512.0
						val width = MenuFontMetrics.cellWidth(index)
						val top = 10.0 - 58 * MenuFontMetrics.SCALE
						val right = left + (width - 2) * MenuFontMetrics.SCALE
						GL11.glTexCoord2d(u, v)
						GL11.glVertex2d(left - 2 * MenuFontMetrics.SCALE, top)
						GL11.glTexCoord2d(u + width / 1024.0, v)
						GL11.glVertex2d(right, top)
						GL11.glTexCoord2d(u + width / 1024.0, v + 80 / 512.0)
						GL11.glVertex2d(right, top + 80 * MenuFontMetrics.SCALE)
						GL11.glTexCoord2d(u, v + 80 / 512.0)
						GL11.glVertex2d(left - 2 * MenuFontMetrics.SCALE, top + 80 * MenuFontMetrics.SCALE)
						left += MenuFontMetrics.advance(index)
					}
				} finally {
					GL11.glEnd()
				}
			} finally {
				if (shaders) GL20.glUseProgram(program)
				GL11.glPopAttrib()
			}
		}
	}

	private fun setColor(color: Color) {
		GL11.glColor4f(color.red / 255f, color.green / 255f, color.blue / 255f, color.alpha / 255f)
	}
}

/** Pure metrics stay stable even before the game-thread texture upload. */
internal object MenuFontMetrics {
	const val SCALE = 10.0 / 52.0
	private val widths =
		checkNotNull(javaClass.getResourceAsStream("/startup-font-widths.txt"))
			.bufferedReader(Charsets.US_ASCII)
			.use { it.readText().trim().split(Regex("\\s+")).map(String::toInt).toIntArray() }
			.also { check(it.size == 95 && it.all { width -> width in 0..60 }) }

	/** Native localised captions fall back as a whole, keeping matching draw/measure metrics. */
	fun supports(text: String): Boolean {
		var position = 0
		while (position < text.length) {
			val character = text[position++]
			if (character == '\u00a7' && position < text.length) {
				position++
				continue
			}
			if (character !in ' '..'~') return false
		}
		return true
	}

	fun advance(index: Int): Double = widths[index] * SCALE

	/** Never sample the unused part of a cell, which may contain neighbouring marks. */
	fun cellWidth(index: Int): Int = widths[index] + 4

	fun width(text: String): Int {
		var width = 0.0
		glyphs(text) { index, _ -> width += advance(index) }
		return ceil(width).toInt()
	}

	/** Vanilla colour/reset codes survive; decorative styles have no atlas variants. */
	fun glyphs(text: String, draw: (index: Int, formatting: Int) -> Unit) {
		var formatting = -1
		var position = 0
		while (position < text.length) {
			val character = text[position++]
			if (character == '\u00a7' && position < text.length) {
				val code = text[position++].lowercaseChar()
				val color = "0123456789abcdef".indexOf(code)
				if (color >= 0) formatting = color else if (code == 'r') formatting = -1
				continue
			}
			draw((if (character in ' '..'~') character else '?').code - 32, formatting)
		}
	}

	fun color(formatting: Int, base: Color): Color {
		if (formatting < 0) return base
		val bright = (formatting shr 3 and 1) * 85
		var red = (formatting shr 2 and 1) * 170 + bright
		val green = (formatting shr 1 and 1) * 170 + bright
		val blue = (formatting and 1) * 170 + bright
		if (formatting == 6) red += 85
		return Color(red, green, blue, base.alpha)
	}
}
