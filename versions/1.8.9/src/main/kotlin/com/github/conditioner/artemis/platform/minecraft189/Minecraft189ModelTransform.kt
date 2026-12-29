package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.ui.render.ModelTransform
import net.minecraft.client.renderer.GlStateManager

internal object Minecraft189ModelTransform : ModelTransform {
	override fun translate(x: Double, y: Double, z: Double) = GlStateManager.translate(x, y, z)

	override fun rotate(angle: Float, x: Float, y: Float, z: Float) = GlStateManager.rotate(angle, x, y, z)

	override fun scale(x: Float, y: Float, z: Float) = GlStateManager.scale(x, y, z)
}
