package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NameTagFeatureRenderer.class)
abstract class NameTagFeatureRendererMixin {
	@Inject(method = "render", at = @At("HEAD"))
	private void artemis$renderNametags(
		SubmitNodeCollection collection,
		MultiBufferSource.BufferSource buffers,
		Font font,
		CallbackInfo callback
	) {
		Minecraft12110Nametags.INSTANCE.render(collection.getNameTagSubmits(), buffers, font);
	}
}
