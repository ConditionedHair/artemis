package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189WaveyCapes;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.layers.LayerCape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LayerCape.class)
abstract class LayerCapeMixin {
	@Inject(
		method = "doRenderLayer(Lnet/minecraft/client/entity/AbstractClientPlayer;FFFFFFF)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V"),
		cancellable = true
	)
	private void artemis$renderWaveyCape(
		AbstractClientPlayer player,
		float limbSwing,
		float limbSwingAmount,
		float partialTicks,
		float age,
		float headYaw,
		float headPitch,
		float scale,
		CallbackInfo callback
	) {
		if (Minecraft189WaveyCapes.INSTANCE.render(player, partialTicks)) callback.cancel();
	}
}
