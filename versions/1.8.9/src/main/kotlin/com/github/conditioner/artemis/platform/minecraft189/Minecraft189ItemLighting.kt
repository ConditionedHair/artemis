package com.github.conditioner.artemis.platform.minecraft189

import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.RenderHelper
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11

internal class Minecraft189ItemLighting : AutoCloseable {
	private val lighting = GL11.glIsEnabled(GL11.GL_LIGHTING)
	private val light0 = GL11.glIsEnabled(GL11.GL_LIGHT0)
	private val light1 = GL11.glIsEnabled(GL11.GL_LIGHT1)
	private val colorMaterial = GL11.glIsEnabled(GL11.GL_COLOR_MATERIAL)
	private val materialFace = GL11.glGetInteger(GL11.GL_COLOR_MATERIAL_FACE)
	private val materialMode = GL11.glGetInteger(GL11.GL_COLOR_MATERIAL_PARAMETER)
	private val shadeModel = GL11.glGetInteger(GL11.GL_SHADE_MODEL)
	private val color = BufferUtils.createFloatBuffer(16)

	init {
		GL11.glGetFloat(GL11.GL_CURRENT_COLOR, color)
		GL11.glPushAttrib(GL11.GL_LIGHTING_BIT)
		RenderHelper.enableGUIStandardItemLighting()
	}

	override fun close() {
		if (lighting) GlStateManager.enableLighting() else GlStateManager.disableLighting()
		if (light0) GlStateManager.enableLight(0) else GlStateManager.disableLight(0)
		if (light1) GlStateManager.enableLight(1) else GlStateManager.disableLight(1)
		if (colorMaterial) GlStateManager.enableColorMaterial()
		else GlStateManager.disableColorMaterial()
		GlStateManager.colorMaterial(materialFace, materialMode)
		GlStateManager.shadeModel(shadeModel)
		GlStateManager.resetColor()
		GlStateManager.color(color.get(0), color.get(1), color.get(2), color.get(3))
		GL11.glPopAttrib()
	}
}
