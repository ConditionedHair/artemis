package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Freelook;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderGlobal.class)
abstract class RenderGlobalMixin {
	@Inject(method = "setupTerrain", at = @At("HEAD"))
	private void artemis$beginView(
		Entity viewer,
		double partialTicks,
		ICamera camera,
		int frame,
		boolean spectator,
		CallbackInfo callback
	) {
		Minecraft189Freelook.INSTANCE.beginView();
	}

	@Inject(method = "setupTerrain", at = @At("RETURN"))
	private void artemis$endView(
		Entity viewer,
		double partialTicks,
		ICamera camera,
		int frame,
		boolean spectator,
		CallbackInfo callback
	) {
		Minecraft189Freelook.INSTANCE.endView();
	}
}
