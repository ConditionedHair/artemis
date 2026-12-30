package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189ItemGlint;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderItem.class)
abstract class RenderItemMixin {
	@Inject(method = "renderItemIntoGUI", at = @At("HEAD"))
	private void artemis$enterSlot(ItemStack stack, int x, int y, CallbackInfo callback) {
		Minecraft189ItemGlint.INSTANCE.enterSlot();
	}

	@Inject(method = "renderItemIntoGUI", at = @At("RETURN"))
	private void artemis$leaveSlot(ItemStack stack, int x, int y, CallbackInfo callback) {
		Minecraft189ItemGlint.INSTANCE.leaveSlot();
	}

	@Inject(method = "renderEffect", at = @At("HEAD"), cancellable = true)
	private void artemis$drawGlint(IBakedModel model, CallbackInfo callback) {
		if (Minecraft189ItemGlint.INSTANCE.draw(model)) callback.cancel();
	}
}
