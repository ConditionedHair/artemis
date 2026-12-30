package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
	@Shadow
	protected abstract boolean shouldShowName(Entity entity, double distance);

	@Redirect(
		method = "extractRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;shouldShowName(Lnet/minecraft/world/entity/Entity;D)Z")
	)
	private boolean artemis$showsName(EntityRenderer<?, ?> renderer, Entity entity, double distance) {
		return Minecraft12110Nametags.INSTANCE.nameVisible(shouldShowName(entity, distance), entity);
	}
}
