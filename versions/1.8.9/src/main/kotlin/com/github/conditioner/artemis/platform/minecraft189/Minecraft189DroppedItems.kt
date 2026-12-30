package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.VanillaOverrides
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType
import net.minecraft.client.resources.model.IBakedModel
import net.minecraft.entity.item.EntityItem
import net.minecraft.util.MathHelper

internal object Minecraft189DroppedItems {
	fun transform(entity: EntityItem, model: IBakedModel, x: Double, y: Double, z: Double, partialTicks: Float): Boolean {
		val bobOffset = MathHelper.sin((entity.age + partialTicks) / 10F + entity.hoverStart) * 0.1F + 0.1F
		val groundScaleY = model.itemCameraTransforms.getTransform(TransformType.GROUND).scale.y
		return VanillaOverrides.transformDroppedItem(
			Minecraft189ModelTransform, x, y, z, groundScaleY, bobOffset, entity.onGround, entity.motionX, entity.motionY,
		)
	}
}
