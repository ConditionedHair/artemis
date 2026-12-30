package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189SkinLayers;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderPlayer.class)
abstract class RenderPlayerMixin {
	@Inject(method = "<init>(Lnet/minecraft/client/renderer/entity/RenderManager;Z)V", at = @At("RETURN"))
	private void artemis$installSkinLayers(RenderManager manager, boolean smallArms, CallbackInfo callback) {
		Minecraft189SkinLayers.INSTANCE.install((RenderPlayer) (Object) this);
	}

	@Inject(method = "setModelVisibilities", at = @At("HEAD"))
	private void artemis$bindSkinLayers(AbstractClientPlayer player, CallbackInfo callback) {
		Minecraft189SkinLayers.INSTANCE.bindPlayer((RenderPlayer) (Object) this, player);
	}
}
