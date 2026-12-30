package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110SkinLayers;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerSkinRenderCache.class)
abstract class PlayerSkinRenderCacheMixin {
	@Inject(method = "playerSkinRenderType", at = @At("RETURN"))
	private static void artemis$rememberHeadSkin(PlayerSkin skin, CallbackInfoReturnable<RenderType> callback) {
		Minecraft12110SkinLayers.INSTANCE.headSkin(callback.getReturnValue(), skin);
	}
}
