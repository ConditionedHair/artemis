package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189ResourcePacks;
import java.awt.image.BufferedImage;
import net.minecraft.client.resources.AbstractResourcePack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractResourcePack.class)
abstract class AbstractResourcePackMixin {
	@Inject(method = "getPackImage", at = @At("RETURN"), cancellable = true)
	private void artemis$scaleIcon(CallbackInfoReturnable<BufferedImage> callback) {
		callback.setReturnValue(Minecraft189ResourcePacks.INSTANCE.scaleIcon(callback.getReturnValue()));
	}
}
