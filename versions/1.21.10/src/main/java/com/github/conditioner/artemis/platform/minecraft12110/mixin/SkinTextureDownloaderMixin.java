package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110SkinLayers;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SkinTextureDownloader.class)
abstract class SkinTextureDownloaderMixin {
	@Inject(method = "registerTextureInManager", at = @At("HEAD"))
	private void artemis$skinDownloaded(
		ClientAsset.Texture texture,
		NativeImage image,
		CallbackInfoReturnable<CompletableFuture<ClientAsset.Texture>> callback
	) {
		Minecraft12110SkinLayers.INSTANCE.skinLoaded(texture.texturePath(), image);
	}
}
