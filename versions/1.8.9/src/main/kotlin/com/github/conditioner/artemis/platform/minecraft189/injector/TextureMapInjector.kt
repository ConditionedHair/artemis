package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.LoadingStage
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Splash

@Hook("net/minecraft/client/renderer/texture/TextureMap")
internal object TextureMapInjector : Injector() {
	@JvmStatic
	@Inject("loadTextureAtlas", "(Lnet/minecraft/client/resources/IResourceManager;)V", At("INVOKE", target = "net/minecraft/client/renderer/texture/TextureAtlasSprite;loadSprite([Ljava/awt/image/BufferedImage;Lnet/minecraft/client/resources/data/AnimationMetadataSection;)V", shift = At.Shift.BEFORE))
	fun onSprite() = Minecraft189Splash.advance(LoadingStage.SPRITES)

	@JvmStatic
	@Inject("loadTextureAtlas", "(Lnet/minecraft/client/resources/IResourceManager;)V", At("INVOKE", target = "net/minecraft/client/renderer/texture/TextureAtlasSprite;generateMipmaps(I)V", shift = At.Shift.BEFORE, ordinal = 0))
	fun onMipmap() = Minecraft189Splash.advance(LoadingStage.MIPMAPS)

	@JvmStatic
	@Inject("loadTextureAtlas", "(Lnet/minecraft/client/resources/IResourceManager;)V", At("INVOKE", target = "net/minecraft/client/renderer/texture/TextureUtil;uploadTextureMipmap([[IIIIIZZ)V", shift = At.Shift.BEFORE))
	fun onUpload() = Minecraft189Splash.advance(LoadingStage.UPLOAD)
}
