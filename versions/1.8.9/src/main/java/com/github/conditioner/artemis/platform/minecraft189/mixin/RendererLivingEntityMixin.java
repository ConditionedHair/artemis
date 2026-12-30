package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.nametag.Minecraft189Nametags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RendererLivingEntity.class)
abstract class RendererLivingEntityMixin {
	@Redirect(
		method = "canRenderName(Lnet/minecraft/entity/EntityLivingBase;)Z",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;isGuiEnabled()Z")
	)
	private boolean artemis$guiEnabled(EntityLivingBase entity) {
		return Minecraft189Nametags.INSTANCE.guiEnabled(Minecraft.isGuiEnabled(), entity);
	}

	@Redirect(
		method = "canRenderName(Lnet/minecraft/entity/EntityLivingBase;)Z",
		at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/RenderManager;livingPlayer:Lnet/minecraft/entity/Entity;")
	)
	private Entity artemis$cameraEntity(RenderManager manager, EntityLivingBase entity) {
		return Minecraft189Nametags.INSTANCE.isCameraEntity(entity, manager.livingPlayer) ? entity : null;
	}

	@Inject(
		method = "renderName(Lnet/minecraft/entity/EntityLivingBase;DDD)V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/RendererLivingEntity;getFontRendererFromRenderManager()Lnet/minecraft/client/gui/FontRenderer;"
		),
		cancellable = true
	)
	private void artemis$renderSneakingName(EntityLivingBase entity, double x, double y, double z, CallbackInfo callback) {
		if (Minecraft189Nametags.INSTANCE.renderSneaking((Render<?>) (Object) this, entity, x, y, z)) callback.cancel();
	}
}
