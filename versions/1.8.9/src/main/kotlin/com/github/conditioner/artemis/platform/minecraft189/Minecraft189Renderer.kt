package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.perf.GuiDrawCalls
import com.github.conditioner.artemis.ui.render.FontRenderer
import com.github.conditioner.artemis.ui.render.GuiRenderer
import java.awt.Color
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.ScaledResolution
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.item.ItemStack
import net.minecraft.util.ResourceLocation
import org.lwjgl.opengl.GL11

/** Minecraft 1.8.9 drawing and GUI-to-framebuffer clipping adapter. */
class Minecraft189Renderer(private val font: FontRenderer = Minecraft189FontRenderer()) : GuiRenderer() {
	override val menuRenderer: GuiRenderer by lazy {
		if (font is Minecraft189MenuFont) this else Minecraft189Renderer(Minecraft189MenuFont())
	}

	override fun beginScreenLayer() {
		// State restoration cannot undo depth written by raised vanilla GUI item geometry.
		// Native changes are scoped without calling Minecraft's cached setters in between.
		GL11.glPushAttrib(GL11.GL_DEPTH_BUFFER_BIT or GL11.GL_SCISSOR_BIT)
		try {
			GL11.glDepthMask(true)
			GL11.glDisable(GL11.GL_SCISSOR_TEST)
			GL11.glClearDepth(1.0)
			GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT)
		} finally {
			GL11.glPopAttrib()
		}
	}

	override fun drawString(
		text: String,
		x: Double,
		y: Double,
		scaleX: Double,
		scaleY: Double,
		color: Color,
	) {
		GuiDrawCalls.record(GuiDrawCalls.Kind.STRING)
		font.drawString(text, x, y, scaleX, scaleY, color)
	}

	override fun getStringWidth(text: String): Int = font.getStringWidth(text)

	override val fontHeight: Int
		get() = font.fontHeight

	override fun enableScissor(x: Double, y: Double, width: Double, height: Double) {
		GuiDrawCalls.record(GuiDrawCalls.Kind.SCISSOR)
		val minecraft = Minecraft.getMinecraft()
		val resolution = ScaledResolution(minecraft)
		val scaledWidth = resolution.scaledWidth_double
		val scaledHeight = resolution.scaledHeight_double
		GL11.glEnable(GL11.GL_SCISSOR_TEST)
		GL11.glScissor(
			(x * minecraft.displayWidth / scaledWidth).toInt(),
			((scaledHeight - (y + height)) * minecraft.displayHeight / scaledHeight).toInt(),
			(width * minecraft.displayWidth / scaledWidth).toInt(),
			(height * minecraft.displayHeight / scaledHeight).toInt(),
		)
	}

	override fun disableScissor() {
		GuiDrawCalls.record(GuiDrawCalls.Kind.SCISSOR)
		GL11.glDisable(GL11.GL_SCISSOR_TEST)
	}

	private object GradientGui : Gui() {
		fun draw(top: Color, bottom: Color) {
			drawGradientRect(0, 0, 1, 1, top.rgb, bottom.rgb)
		}
	}

	override fun drawRectangle(x: Double, y: Double, width: Double, height: Double, color: Color) {
		if (width == 0.0 || height == 0.0) return
		GuiDrawCalls.record(GuiDrawCalls.Kind.RECTANGLE)
		Minecraft189RenderState().use {
			GlStateManager.translate(x, y, 0.0)
			GlStateManager.scale(width, height, 1.0)
			Gui.drawRect(0, 0, 1, 1, color.rgb)
		}
	}

	override fun drawGradientRectangle(
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		top: Color,
		bottom: Color,
	) {
		if (width == 0.0 || height == 0.0) return
		GuiDrawCalls.record(GuiDrawCalls.Kind.GRADIENT)
		Minecraft189RenderState().use {
			GlStateManager.translate(x, y, 0.0)
			GlStateManager.scale(width, height, 1.0)
			GradientGui.draw(top, bottom)
		}
	}

	override fun drawImage(
		image: Any?,
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		u: Double,
		v: Double,
		regionWidth: Double,
		regionHeight: Double,
		textureWidth: Double,
		textureHeight: Double,
	) = drawImage(image, x, y, width, height, u, v, regionWidth, regionHeight, textureWidth, textureHeight, 1.0)

	override fun drawImage(
		image: Any?,
		x: Double,
		y: Double,
		width: Double,
		height: Double,
		u: Double,
		v: Double,
		regionWidth: Double,
		regionHeight: Double,
		textureWidth: Double,
		textureHeight: Double,
		alpha: Double,
	) {
		if (width == 0.0 || height == 0.0 || regionWidth == 0.0 || regionHeight == 0.0) return
		if (alpha <= 0.0) return
		GuiDrawCalls.record(GuiDrawCalls.Kind.IMAGE)
		Minecraft189RenderState().use {
			GlStateManager.enableTexture2D()
			GlStateManager.enableBlend()
			GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
			GlStateManager.translate(x, y, 0.0)
			GlStateManager.scale(width / regionWidth, height / regionHeight, 1.0)
			GlStateManager.color(1f, 1f, 1f, alpha.coerceIn(0.0, 1.0).toFloat())
			Minecraft.getMinecraft().textureManager.bindTexture(image as ResourceLocation?)
			Gui.drawModalRectWithCustomSizedTexture(
				0,
				0,
				u.toFloat(),
				v.toFloat(),
				regionWidth.toInt(),
				regionHeight.toInt(),
				textureWidth.toFloat(),
				textureHeight.toFloat(),
			)
		}
	}

	override fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double) {
		drawItem(item, x, y, scaleX, scaleY, false, null)
	}

	override fun drawItem(
		item: Any?,
		x: Double,
		y: Double,
		scaleX: Double,
		scaleY: Double,
		decorations: Boolean,
		countOverride: String?,
	) {
		if (item == null) return
		GuiDrawCalls.record(GuiDrawCalls.Kind.ITEM)
		val stack = item as ItemStack
		val minecraft = Minecraft.getMinecraft()
		val renderer = minecraft.renderItem
		val previousZ = renderer.zLevel
		Minecraft189RenderState().use {
			Minecraft189ItemLighting().use {
				try {
					GlStateManager.enableBlend()
					GlStateManager.enableTexture2D()
					GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
					GlStateManager.color(1f, 1f, 1f, 1f)
					GlStateManager.translate(x, y, 0.0)
					GlStateManager.scale(scaleX, scaleY, 1.0)
					renderer.renderItemAndEffectIntoGUI(stack, 0, 0)
					if (decorations) {
						renderer.renderItemOverlayIntoGUI(
							minecraft.fontRendererObj,
							stack,
							0,
							0,
							countOverride,
						)
					}
				} finally {
					renderer.zLevel = previousZ
				}
			}
		}
	}

	override fun drawHotbar(
		x: Double,
		y: Double,
		slots: Int,
		vertical: Boolean,
		scaleX: Double,
		scaleY: Double,
	) {
		require(slots in 1..5) { "Hotbar slots must be between 1 and 5" }
		GuiDrawCalls.record(GuiDrawCalls.Kind.HOTBAR)
		Minecraft189RenderState().use {
			GlStateManager.enableTexture2D()
			GlStateManager.enableBlend()
			GlStateManager.disableLighting()
			GlStateManager.disableDepth()
			GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
			GlStateManager.color(1f, 1f, 1f, 1f)
			GlStateManager.translate(x, y, 0.0)
			GlStateManager.scale(scaleX, scaleY, 1.0)
			if (vertical) {
				GlStateManager.translate(22.0, 0.0, 0.0)
				GlStateManager.rotate(90f, 0f, 0f, 1f)
			}
			Minecraft.getMinecraft()
				.textureManager
				.bindTexture(ResourceLocation("minecraft", "textures/gui/widgets.png"))
			// Keep the left edge and whole slots, then splice in the vanilla right edge.
			val stripWidth = slots * 20 + 1
			Gui.drawModalRectWithCustomSizedTexture(
				0,
				0,
				0f,
				0f,
				stripWidth,
				22,
				256f,
				256f,
			)
			Gui.drawModalRectWithCustomSizedTexture(
				stripWidth,
				0,
				181f,
				0f,
				1,
				22,
				256f,
				256f,
			)
		}
	}

	private fun arcState(color: Color) {
		GlStateManager.enableBlend()
		GlStateManager.disableTexture2D()
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
		GlStateManager.color(
			color.red / 255f,
			color.green / 255f,
			color.blue / 255f,
			color.alpha / 255f,
		)
	}

	override fun drawDiscs(discs: List<Disc>) {
		if (discs.isEmpty()) return
		GuiDrawCalls.record(GuiDrawCalls.Kind.DISC)
		Minecraft189RenderState().use {
			arcState(Color.WHITE)
			val tessellator = Tessellator.getInstance()
			val vertices = tessellator.worldRenderer
			vertices.begin(4, DefaultVertexFormats.POSITION_COLOR)
			for (disc in discs) {
				val color = disc.color
				if (color.alpha == 0 || disc.radius <= 0.0) continue
				// Sixteen sides are sufficient for these small HUD indicators.
				for (step in 0 until 16) {
					val a = Math.PI * 2 * step / 16
					val b = Math.PI * 2 * (step + 1) / 16
					vertices.pos(disc.x, disc.y, 0.0).color(color.red, color.green, color.blue, color.alpha).endVertex()
					vertices.pos(disc.x + Math.sin(a) * disc.radius, disc.y + Math.cos(a) * disc.radius, 0.0)
						.color(color.red, color.green, color.blue, color.alpha).endVertex()
					vertices.pos(disc.x + Math.sin(b) * disc.radius, disc.y + Math.cos(b) * disc.radius, 0.0)
						.color(color.red, color.green, color.blue, color.alpha).endVertex()
				}
			}
			tessellator.draw()
		}
	}

	override fun drawTriangle(
		x1: Double,
		y1: Double,
		x2: Double,
		y2: Double,
		x3: Double,
		y3: Double,
		color: Color,
	) {
		if (color.alpha == 0) return
		GuiDrawCalls.record(GuiDrawCalls.Kind.TRIANGLE)
		Minecraft189RenderState().use {
			arcState(color)
			GlStateManager.disableCull()
			val vertices = Tessellator.getInstance().worldRenderer
			vertices.begin(4, DefaultVertexFormats.POSITION)
			vertices.pos(x1, y1, 0.0).endVertex()
			vertices.pos(x2, y2, 0.0).endVertex()
			vertices.pos(x3, y3, 0.0).endVertex()
			Tessellator.getInstance().draw()
		}
	}

	override fun drawArc(x: Double, y: Double, radius: Double, start: Int, end: Int, color: Color) {
		GuiDrawCalls.record(GuiDrawCalls.Kind.ARC)
		Minecraft189RenderState().use {
			arcState(color)
			val vertices = Tessellator.getInstance().worldRenderer
			vertices.begin(6, DefaultVertexFormats.POSITION)
			vertices.pos(x, y, 0.0).endVertex()
			for (step in (start / 360.0 * 100).toInt()..(end / 360.0 * 100).toInt()) {
				val angle = Math.PI * 2 * step / 100 + Math.PI
				vertices
					.pos(x + Math.sin(angle) * radius, y + Math.cos(angle) * radius, 0.0)
					.endVertex()
			}
			Tessellator.getInstance().draw()
		}
	}

	override fun drawHollowArc(
		x: Double,
		y: Double,
		radius: Double,
		start: Int,
		end: Int,
		thickness: Double,
		color: Color,
	) {
		GuiDrawCalls.record(GuiDrawCalls.Kind.HOLLOW_ARC)
		Minecraft189RenderState().use {
			arcState(color)
			val vertices = Tessellator.getInstance().worldRenderer
			val middle = (start + end) / 2
			val directionX = if (middle > 180) -1 else 1
			val directionY = if (middle > 90 && middle < 270) -1 else 1
			var offset = 0.0
			while (offset < thickness) {
				vertices.begin(3, DefaultVertexFormats.POSITION)
				for (step in
				((start + offset * 5) / 360 * 100).toInt()..((end - offset * 5) / 360 * 100)
					.toInt()) {
					val angle = Math.PI * 2 * step / 100 + Math.PI
					vertices
						.pos(
							x +
								Math.sin(angle) * radius +
								Math.sin(middle.toDouble()) * directionX * offset,
							y +
								Math.cos(angle) * radius +
								Math.cos(middle.toDouble()) * directionY * offset,
							0.0,
						)
						.endVertex()
				}
				Tessellator.getInstance().draw()
				offset += 0.1
			}
		}
	}
}
