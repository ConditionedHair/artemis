package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Camera;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ActiveRenderInfo.class)
abstract class ActiveRenderInfoMixin {
	@Inject(method = "updateRenderInfo", at = @At("RETURN"))
	private static void artemis$captureCamera(EntityPlayer player, boolean mirrored, CallbackInfo callback) {
		Minecraft189Camera.INSTANCE.capture();
	}
}
