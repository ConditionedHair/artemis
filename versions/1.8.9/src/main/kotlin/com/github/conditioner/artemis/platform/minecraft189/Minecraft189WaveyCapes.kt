package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.waveycapes.CapeMotion
import com.github.conditioner.artemis.mod.impl.waveycapes.CapeShape
import com.github.conditioner.artemis.mod.impl.waveycapes.WaveyCapesMod
import net.minecraft.client.Minecraft
import net.minecraft.client.entity.AbstractClientPlayer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.client.renderer.vertex.VertexFormat
import net.minecraft.client.renderer.vertex.VertexFormatElement
import org.lwjgl.opengl.GL11

internal object Minecraft189WaveyCapes {
	private const val BACK_OFFSET = 0.125f
	private const val SNEAK_DROP = 0.125f
	private const val SNEAK_LEAN = 25f

	private val floatNormal =
		VertexFormatElement(0, VertexFormatElement.EnumType.FLOAT, VertexFormatElement.EnumUsage.NORMAL, 3)
	private val capeFormat =
		VertexFormat()
			.addElement(DefaultVertexFormats.POSITION_3F)
			.addElement(DefaultVertexFormats.TEX_2F)
			.addElement(floatNormal)

	fun render(player: AbstractClientPlayer, partialTicks: Float): Boolean {
		val minecraft = Minecraft.getMinecraft()
		val distanceSquared = minecraft.renderViewEntity?.getDistanceSqToEntity(player) ?: 0.0
		val self = player === minecraft.thePlayer
		val shape =
			WaveyCapesMod.shape(player, self, distanceSquared, player.ticksExisted, partialTicks) { motion(player) } ?: return false
		GlStateManager.pushMatrix()
		GlStateManager.translate(0f, 0f, BACK_OFFSET)
		if (player.isSneaking) {
			GlStateManager.rotate(SNEAK_LEAN, 1f, 0f, 0f)
			GlStateManager.translate(0f, SNEAK_DROP, 0f)
		}
		draw(shape)
		GlStateManager.popMatrix()
		return true
	}

	private fun motion(player: AbstractClientPlayer) =
		CapeMotion(
			x = player.posX - player.prevPosX,
			y = player.posY - player.prevPosY,
			z = player.posZ - player.prevPosZ,
			bodyYaw = player.renderYawOffset,
			bodyLean = if (player.isSneaking) Math.toRadians(SNEAK_LEAN.toDouble()).toFloat() else 0f,
			inWater = player.isInWater,
		)

	private fun draw(shape: CapeShape) {
		val tessellator = Tessellator.getInstance()
		val buffer = tessellator.worldRenderer
		buffer.begin(GL11.GL_QUADS, capeFormat)
		shape.write { x, y, z, u, v, normalX, normalY, normalZ ->
			buffer
				.pos(x.toDouble(), y.toDouble(), z.toDouble())
				.tex(u.toDouble(), v.toDouble())
				.normal(normalX, normalY, normalZ)
				.endVertex()
		}
		tessellator.draw()
	}
}
