package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.resource.ImageResources
import com.github.conditioner.artemis.ui.render.FontRenderer
import java.awt.Color
import com.github.conditioner.artemis.ui.chrome.MenuFontMetrics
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
