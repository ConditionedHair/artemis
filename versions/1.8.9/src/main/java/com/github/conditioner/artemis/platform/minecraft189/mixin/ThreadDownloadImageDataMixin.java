package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189SkinLayers;
import java.awt.image.BufferedImage;
import net.minecraft.client.renderer.ThreadDownloadImageData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThreadDownloadImageData.class)
abstract class ThreadDownloadImageDataMixin {
	@Inject(method = "setBufferedImage", at = @At("HEAD"))
	private void artemis$skinLoaded(BufferedImage image, CallbackInfo callback) {
		Minecraft189SkinLayers.INSTANCE.skinLoaded((ThreadDownloadImageData) (Object) this, image);
	}
}
