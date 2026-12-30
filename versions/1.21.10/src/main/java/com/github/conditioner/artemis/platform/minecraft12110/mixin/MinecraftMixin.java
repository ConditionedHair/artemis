package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.client.ArtemisClient;
import com.github.conditioner.artemis.event.EventManager;
import com.github.conditioner.artemis.event.impl.CloseGameEvent;
import com.github.conditioner.artemis.event.impl.TickEvent;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "run", at = @At("HEAD"))
	private void artemis$start(CallbackInfo callback) {
		ArtemisClient.INSTANCE.initialize("1.21.10");
		System.out.println("[Artemis] Started on Minecraft 1.21.10");
	}

	@Inject(method = "tick", at = @At("RETURN"))
	private void artemis$tick(CallbackInfo callback) {
		EventManager.INSTANCE.call(new TickEvent());
	}

	@Inject(method = "destroy", at = @At("HEAD"))
	private void artemis$close(CallbackInfo callback) {
		EventManager.INSTANCE.call(new CloseGameEvent());
	}
}
