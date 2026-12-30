package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.mod.VanillaOverrides;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LayerArmorBase.class)
abstract class LayerArmorBaseMixin {
	@Inject(method = "shouldCombineTextures", at = @At("HEAD"), cancellable = true)
	private void artemis$combineTextures(CallbackInfoReturnable<Boolean> callback) {
		callback.setReturnValue(VanillaOverrides.INSTANCE.getCombinesArmorTextures());
	}
}
