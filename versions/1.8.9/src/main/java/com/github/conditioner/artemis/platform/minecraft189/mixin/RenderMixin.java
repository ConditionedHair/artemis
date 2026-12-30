package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.nametag.Minecraft189Nametags;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Render.class)
abstract class RenderMixin {
	@Inject(
		method = "renderLivingLabel",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/Render;getFontRendererFromRenderManager()Lnet/minecraft/client/gui/FontRenderer;"),
		cancellable = true
	)
	private void artemis$renderLabel(
		Entity entity,
		String text,
		double x,
		double y,
		double z,
		int maximumDistance,
		CallbackInfo callback
	) {
		if (Minecraft189Nametags.INSTANCE.renderLabel((Render<?>) (Object) this, entity, text, x, y, z)) callback.cancel();
	}
}
