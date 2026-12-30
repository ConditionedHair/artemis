package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189LegacyAnimations;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LayerHeldItem.class)
abstract class LayerHeldItemMixin {
	@Inject(
		method = "doRenderLayer",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V", shift = At.Shift.AFTER)
	)
	private void artemis$alignWithArm(
		EntityLivingBase holder,
		float limbSwing,
		float limbSwingAmount,
		float partialTicks,
		float age,
		float headYaw,
		float headPitch,
		float scale,
		CallbackInfo callback
	) {
		Minecraft189LegacyAnimations.INSTANCE.alignWithSneakingArm(holder);
	}

	@Redirect(
		method = "doRenderLayer",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItem(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"
		)
	)
	private void artemis$renderItem(ItemRenderer renderer, EntityLivingBase holder, ItemStack stack, TransformType type) {
		Minecraft189LegacyAnimations.INSTANCE.renderThirdPerson(renderer, holder, stack, type);
	}
}
