package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189LegacyAnimations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(ItemRenderer.class)
abstract class ItemRendererMixin {
	@Shadow
	@Final
	private Minecraft mc;

	@Shadow
	private ItemStack itemToRender;

	@Shadow
	private void transformFirstPersonItem(float equipProgress, float swingProgress) {
	}

	@Redirect(
		method = "renderItemInFirstPerson",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemRenderer;transformFirstPersonItem(FF)V"),
		slice = @Slice(to = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemRenderer;doItemUsedTransformations(F)V")),
		require = 4
	)
	private void artemis$transformUsedItem(ItemRenderer renderer, float equipProgress, float noSwing, float partialTicks) {
		Minecraft189LegacyAnimations.INSTANCE.transformFirstPerson(
			this::transformFirstPersonItem,
			itemToRender,
			equipProgress,
			mc.thePlayer.getSwingProgress(partialTicks)
		);
	}

	@Redirect(
		method = "renderItemInFirstPerson",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItem(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"
		)
	)
	private void artemis$renderItem(ItemRenderer renderer, EntityLivingBase holder, ItemStack stack, TransformType type) {
		Minecraft189LegacyAnimations.INSTANCE.renderFirstPerson(renderer, holder, stack, type);
	}

	@Redirect(
		method = "doBowTransformations",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;scale(FFF)V")
	)
	private void artemis$stretchBow(float x, float y, float stretch) {
		Minecraft189LegacyAnimations.INSTANCE.stretchBow(itemToRender, x, y, stretch);
	}
}
