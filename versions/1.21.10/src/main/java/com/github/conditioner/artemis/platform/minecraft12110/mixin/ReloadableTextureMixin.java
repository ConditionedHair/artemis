package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110SkinLayers;
import net.minecraft.client.renderer.texture.ReloadableTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ReloadableTexture.class)
abstract class ReloadableTextureMixin {
	@Inject(method = "apply", at = @At("HEAD"))
	private void artemis$textureLoaded(TextureContents contents, CallbackInfo callback) {
		ResourceLocation texture = ((ReloadableTexture) (Object) this).resourceId();
		Minecraft12110SkinLayers.INSTANCE.textureLoaded(texture, contents.image());
	}
}
