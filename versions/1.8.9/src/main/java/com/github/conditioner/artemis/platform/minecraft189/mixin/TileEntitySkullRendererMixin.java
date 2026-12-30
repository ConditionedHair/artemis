package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189SkinLayers;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.renderer.tileentity.TileEntitySkullRenderer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TileEntitySkullRenderer.class)
abstract class TileEntitySkullRendererMixin {
	@Inject(method = "renderSkull", at = @At("HEAD"))
	private void artemis$beginHead(
		float x,
		float y,
		float z,
		EnumFacing facing,
		float rotation,
		int type,
		GameProfile profile,
		int damage,
		CallbackInfo callback
	) {
		Minecraft189SkinLayers.INSTANCE.beginHead(x, y, z);
	}

	@ModifyArg(
		method = "renderSkull",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/tileentity/TileEntitySkullRenderer;bindTexture(Lnet/minecraft/util/ResourceLocation;)V",
			ordinal = 4
		)
	)
	private ResourceLocation artemis$bindHead(ResourceLocation skin) {
		Minecraft189SkinLayers.INSTANCE.bindHead(skin);
		return skin;
	}
}
