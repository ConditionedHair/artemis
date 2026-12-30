package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.LoadingStage;
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Splash;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureMap.class)
abstract class TextureMapMixin {
	@Inject(
		method = "loadTextureAtlas",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;loadSprite([Ljava/awt/image/BufferedImage;Lnet/minecraft/client/resources/data/AnimationMetadataSection;)V"
		)
	)
	private void artemis$loadSprite(IResourceManager resources, CallbackInfo callback) {
		Minecraft189Splash.INSTANCE.advance(LoadingStage.SPRITES);
	}

	@Inject(
		method = "loadTextureAtlas",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;generateMipmaps(I)V",
			ordinal = 0
		)
	)
	private void artemis$generateMipmaps(IResourceManager resources, CallbackInfo callback) {
		Minecraft189Splash.INSTANCE.advance(LoadingStage.MIPMAPS);
	}

	@Inject(
		method = "loadTextureAtlas",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/texture/TextureUtil;uploadTextureMipmap([[IIIIIZZ)V",
			ordinal = 0
		)
	)
	private void artemis$upload(IResourceManager resources, CallbackInfo callback) {
		Minecraft189Splash.INSTANCE.advance(LoadingStage.UPLOAD);
	}
}
