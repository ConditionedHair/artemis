package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110SkinLayers
import com.mojang.blaze3d.platform.NativeImage
import net.minecraft.core.ClientAsset

@Hook("net/minecraft/client/renderer/texture/SkinTextureDownloader")
internal object SkinTextureDownloaderInjector : Injector() {
	@JvmStatic
	@Inject(
		"registerTextureInManager",
		"(Lnet/minecraft/core/ClientAsset\$Texture;Lcom/mojang/blaze3d/platform/NativeImage;)" +
			"Ljava/util/concurrent/CompletableFuture;",
		At("HEAD"),
	)
	fun skinDownloaded(downloader: Any, texture: Any, image: Any) =
		Minecraft12110SkinLayers.skinLoaded((texture as ClientAsset.Texture).texturePath(), image as NativeImage)
}
