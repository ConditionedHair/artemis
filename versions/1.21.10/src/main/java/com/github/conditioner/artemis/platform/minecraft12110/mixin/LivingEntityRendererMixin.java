package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
	@Redirect(
		method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;renderNames()Z")
	)
	private boolean artemis$rendersNames(LivingEntity entity, double distance) {
		return Minecraft12110Nametags.INSTANCE.guiEnabled(Minecraft.renderNames(), entity);
	}

	@Redirect(
		method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getCameraEntity()Lnet/minecraft/world/entity/Entity;")
	)
	private Entity artemis$cameraEntity(Minecraft client, LivingEntity entity, double distance) {
		return Minecraft12110Nametags.INSTANCE.isCameraEntity(entity, client.getCameraEntity()) ? entity : null;
	}
}
