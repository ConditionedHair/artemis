package com.github.conditioner.artemis.platform.minecraft189.nametag

import com.github.conditioner.artemis.mod.impl.nametag.NametagStyle
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189RenderState
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.entity.Render
import net.minecraft.entity.Entity
import org.lwjgl.opengl.GL11

/** Independent fixed-function label painter. Retains vanilla depth behaviour and billboard axes. */
internal object NativeNametagRenderer {
	// Keep bold/italic/reset codes, but discard embedded RGB codes for an explicit override.
	private val colorCodes = Regex("(?i)§[0-9a-f]")
	fun draw(renderer: Render<*>, entity: Entity, label: String, x: Double, y: Double, z: Double, style: NametagStyle, sneaking: Boolean) {
		val manager = renderer.renderManager
		val font = renderer.fontRendererFromRenderManager
		val text = if (style.customTextColor) label.replace(colorCodes, "§r") else label
		val halfWidth = font.getStringWidth(text) / 2
		val baseline = if (label == "deadmau5") -10.0 else 0.0
		val state = Minecraft189RenderState()
		try {
			GlStateManager.translate(x, y + entity.height + 0.5 + style.verticalOffset, z)
			GlStateManager.rotate(-manager.playerViewY, 0f, 1f, 0f)
			GlStateManager.rotate(manager.playerViewX, 1f, 0f, 0f)
			val scale = 0.02666667 * style.scale
			GlStateManager.scale(-scale, -scale, scale)
			if (sneaking) GlStateManager.translate(0.0, 9.374999, 0.0)
			GlStateManager.disableLighting()
			GlStateManager.disableCull()
			GlStateManager.enableBlend()
			GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
			// Low user-selected alpha must not be discarded by vanilla's 0.1 alpha test.
			GlStateManager.enableAlpha()
			GlStateManager.alphaFunc(GL11.GL_GREATER, 0f)
			GlStateManager.depthMask(false)
			if (sneaking) GlStateManager.enableDepth() else GlStateManager.disableDepth()
			if (style.background && style.backgroundAlpha > 0.0) {
				GlStateManager.disableTexture2D()
				val color = style.backgroundColor
				GlStateManager.color(color.red / 255f, color.green / 255f, color.blue / 255f, style.backgroundAlpha.toFloat())
				roundedBackground(-halfWidth - style.padding, baseline - style.padding, halfWidth + style.padding, baseline + 7.0 + style.padding, style.cornerRadius)
			}
			GlStateManager.enableTexture2D()
			val rgb = if (style.customTextColor) style.textColor.rgb else 0xffffff
			fun textPass(opacity: Double) {
				if (opacity <= 0.0) return
				// The 1.8.9 FontRenderer promotes alpha 0..3 to opaque.
				val alpha = (opacity.coerceIn(0.0, 1.0) * 255.0).roundToInt().coerceIn(4, 255)
				val argb = (rgb and 0xffffff) or (alpha shl 24)
				font.drawString(text, -halfWidth.toFloat(), baseline.toFloat(), argb, style.textShadow)
			}
			if (sneaking) {
				GlStateManager.depthMask(true)
				textPass(style.textAlpha * (32.0 / 255.0))
			} else {
				textPass(style.textAlpha * (32.0 / 255.0))
				GlStateManager.enableDepth()
				GlStateManager.depthMask(true)
				textPass(style.textAlpha)
			}
		} finally {
			state.close()
		}
	}

	private fun roundedBackground(left: Double, top: Double, right: Double, bottom: Double, radius: Double) {
		val r = radius.coerceIn(0.0, min((right - left) / 2.0, (bottom - top) / 2.0))
		GL11.glBegin(GL11.GL_TRIANGLE_FAN)
		try {
			GL11.glVertex3d((left + right) / 2.0, (top + bottom) / 2.0, 0.0)
			for (corner in 0..3) {
				val centerX = if (corner == 0 || corner == 3) right - r else left + r
				val centerY = if (corner < 2) bottom - r else top + r
				for (step in 0..8) {
					val angle = Math.toRadians(corner * 90.0 + step * 90.0 / 8.0)
					GL11.glVertex3d(centerX + cos(angle) * r, centerY + sin(angle) * r, 0.0)
				}
			}
			GL11.glVertex3d(right, bottom - r, 0.0)
		} finally {
			GL11.glEnd()
		}
	}
}
