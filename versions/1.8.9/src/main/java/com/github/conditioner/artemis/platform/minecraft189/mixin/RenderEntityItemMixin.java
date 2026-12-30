package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189DroppedItems;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderEntityItem;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.item.EntityItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RenderEntityItem.class)
abstract class RenderEntityItemMixin {
	@Unique
	private boolean artemis$transformed;

	@Redirect(
		method = "func_177077_a",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V", ordinal = 0)
	)
	private void artemis$translate(
		float x,
		float y,
		float z,
		EntityItem entity,
		double entityX,
		double entityY,
		double entityZ,
		float partialTicks,
		IBakedModel model
	) {
		artemis$transformed =
			Minecraft189DroppedItems.INSTANCE.transform(entity, model, entityX, entityY, entityZ, partialTicks);
		if (!artemis$transformed) GlStateManager.translate(x, y, z);
	}

	@Redirect(
		method = "func_177077_a",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;rotate(FFFF)V", ordinal = 0)
	)
	private void artemis$rotate(float angle, float x, float y, float z) {
		if (!artemis$transformed) GlStateManager.rotate(angle, x, y, z);
	}
}
