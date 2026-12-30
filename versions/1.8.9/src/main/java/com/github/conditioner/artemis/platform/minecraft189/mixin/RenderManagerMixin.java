package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Freelook;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderManager.class)
abstract class RenderManagerMixin {
	@Inject(method = "cacheActiveRenderInfo", at = @At("HEAD"))
	private void artemis$beginView(
		World world,
		FontRenderer font,
		Entity viewer,
		Entity target,
		GameSettings settings,
		float partialTicks,
		CallbackInfo callback
	) {
		Minecraft189Freelook.INSTANCE.beginView();
	}

	@Inject(method = "cacheActiveRenderInfo", at = @At("RETURN"))
	private void artemis$endView(
		World world,
		FontRenderer font,
		Entity viewer,
		Entity target,
		GameSettings settings,
		float partialTicks,
		CallbackInfo callback
	) {
		Minecraft189Freelook.INSTANCE.endView();
	}
}
