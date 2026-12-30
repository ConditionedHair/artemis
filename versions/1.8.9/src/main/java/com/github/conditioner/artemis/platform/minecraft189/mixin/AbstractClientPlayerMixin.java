package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.mod.VanillaOverrides;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
abstract class AbstractClientPlayerMixin {
	@Inject(method = "getLocationCape", at = @At("RETURN"), cancellable = true)
	private void artemis$replaceCape(CallbackInfoReturnable<ResourceLocation> callback) {
		GameProfile profile = ((AbstractClientPlayer) (Object) this).getGameProfile();
		Object cape = VanillaOverrides.INSTANCE.capeTexture(profile.getName());
		if (cape != null) callback.setReturnValue((ResourceLocation) cape);
	}
}
