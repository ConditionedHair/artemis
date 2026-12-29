package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.VanillaOverrides
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.WorldRenderer
import net.minecraft.client.renderer.block.model.BakedQuad
import net.minecraft.client.renderer.texture.TextureAtlasSprite
import net.minecraft.client.renderer.texture.TextureMap
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraft.client.resources.model.IBakedModel
import net.minecraft.util.EnumFacing
import net.minecraft.util.ResourceLocation
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11

internal object Minecraft189ItemGlint {
	private const val HELD_COLOR = 0xFF61309B.toInt()
	private const val SLOT_COLOR = 0xFF7F3FCC.toInt()
	private const val HELD_SCALE = 0.125F
	private const val FIRST_PERIOD = 3000L
	private const val SECOND_PERIOD = 4873L
	private const val SLOT_ITEM_SIZE = 16F
	private const val GLINT_SIZE = 256F
	private const val SLOT_MARGIN = 2F
	private const val SLOT_SLANT = 4F

	private val texture = ResourceLocation("textures/misc/enchanted_item_glint.png")
	private val slotMatrix = BufferUtils.createFloatBuffer(16)
	private var inSlot = false

	fun enterSlot() {
		inSlot = true
	}

	fun leaveSlot() {
		inSlot = false
	}

	fun draw(model: IBakedModel): Boolean {
		if (!VanillaOverrides.drawsClassicGlint || model.isGui3d) return false
		val sprite = model.particleTexture ?: return false
		val textures = Minecraft.getMinecraft().textureManager
		GlStateManager.depthMask(false)
		GlStateManager.depthFunc(GL11.GL_EQUAL)
		GlStateManager.disableLighting()
		textures.bindTexture(texture)
		GlStateManager.matrixMode(GL11.GL_TEXTURE)
		if (inSlot) {
			GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ONE)
			slotLayer(model, sprite)
		} else {
			GlStateManager.blendFunc(GL11.GL_SRC_COLOR, GL11.GL_ONE)
			heldLayer(model, sprite, progress(FIRST_PERIOD), -50F)
			heldLayer(model, sprite, -progress(SECOND_PERIOD), 10F)
		}
		GlStateManager.matrixMode(GL11.GL_MODELVIEW)
		GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA)
		GlStateManager.enableLighting()
		GlStateManager.depthFunc(GL11.GL_LEQUAL)
		GlStateManager.depthMask(true)
		textures.bindTexture(TextureMap.locationBlocksTexture)
		return true
	}

	private fun progress(period: Long): Float = (Minecraft.getSystemTime() % period).toFloat() / period

	private fun heldLayer(model: IBakedModel, sprite: TextureAtlasSprite, offset: Float, angle: Float) {
		GlStateManager.pushMatrix()
		GlStateManager.scale(HELD_SCALE, HELD_SCALE, HELD_SCALE)
		GlStateManager.translate(offset / HELD_SCALE, 0F, 0F)
		GlStateManager.rotate(angle, 0F, 0F, 1F)
		GlStateManager.scale(1F / (sprite.minU - sprite.maxU), 1F / (sprite.maxV - sprite.minV), 1F)
		GlStateManager.translate(-sprite.maxU, -sprite.minV, 0F)
		drawQuads(model, HELD_COLOR)
		GlStateManager.popMatrix()
	}

	private fun slotLayer(model: IBakedModel, sprite: TextureAtlasSprite) {
		val span = SLOT_ITEM_SIZE / GLINT_SIZE
		val margin = SLOT_MARGIN / GLINT_SIZE
		slotMatrix.clear()
		slotMatrix.put(floatArrayOf(span, 0F, 0F, 0F))
		slotMatrix.put(floatArrayOf(span * SLOT_SLANT, span, 0F, 0F))
		slotMatrix.put(floatArrayOf(0F, 0F, 1F, 0F))
		slotMatrix.put(floatArrayOf(progress(FIRST_PERIOD) + margin * (1F + SLOT_SLANT), margin, 0F, 1F))
		slotMatrix.flip()
		GlStateManager.pushMatrix()
		GlStateManager.multMatrix(slotMatrix)
		GlStateManager.scale(1F / (sprite.maxU - sprite.minU), 1F / (sprite.maxV - sprite.minV), 1F)
		GlStateManager.translate(-sprite.minU, -sprite.minV, 0F)
		drawQuads(model, SLOT_COLOR)
		GlStateManager.popMatrix()
	}

	private fun drawQuads(model: IBakedModel, color: Int) {
		val tessellator = Tessellator.getInstance()
		val buffer = tessellator.worldRenderer
		buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.ITEM)
		EnumFacing.values().forEach { addQuads(buffer, model.getFaceQuads(it), color) }
		addQuads(buffer, model.generalQuads, color)
		tessellator.draw()
	}

	private fun addQuads(buffer: WorldRenderer, quads: List<BakedQuad>, color: Int) =
		quads.forEach {
			buffer.addVertexData(it.vertexData)
			buffer.putColor4(color)
		}
}
