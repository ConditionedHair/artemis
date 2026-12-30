package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110SkinLayers;
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110WaveyCapes;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
	@Inject(method = "renderHand", at = @At("HEAD"))
	private void artemis$bindHand(
		PoseStack pose,
		SubmitNodeCollector collector,
		int light,
		ResourceLocation skin,
		ModelPart arm,
		boolean sleeve,
		CallbackInfo callback
	) {
		Minecraft12110SkinLayers.INSTANCE.bindHand(skin, arm);
	}

	@Inject(method = "extractCapeState", at = @At("RETURN"))
	private void artemis$extractCapeShape(Avatar avatar, AvatarRenderState state, float partialTicks, CallbackInfo callback) {
		Minecraft12110WaveyCapes.INSTANCE.extract(avatar, state, partialTicks);
	}
}
