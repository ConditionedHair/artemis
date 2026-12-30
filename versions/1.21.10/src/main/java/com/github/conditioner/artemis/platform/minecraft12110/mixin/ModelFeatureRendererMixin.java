package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110SkinLayers;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelFeatureRenderer.class)
abstract class ModelFeatureRendererMixin {
	@Inject(method = "renderModel", at = @At("HEAD"))
	private void artemis$beginSkinLayers(
		SubmitNodeStorage.ModelSubmit<?> submit,
		RenderType renderType,
		VertexConsumer consumer,
		OutlineBufferSource outlines,
		MultiBufferSource.BufferSource buffers,
		CallbackInfo callback
	) {
		Minecraft12110SkinLayers.INSTANCE.begin(submit, renderType);
	}

	@Inject(method = "renderModel", at = @At("RETURN"))
	private void artemis$endSkinLayers(
		SubmitNodeStorage.ModelSubmit<?> submit,
		RenderType renderType,
		VertexConsumer consumer,
		OutlineBufferSource outlines,
		MultiBufferSource.BufferSource buffers,
		CallbackInfo callback
	) {
		Minecraft12110SkinLayers.INSTANCE.end();
	}
}
