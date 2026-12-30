package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Freelook;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class EntityMixin {
	@Inject(method = "turn", at = @At("HEAD"), cancellable = true)
	private void artemis$turnCamera(double yaw, double pitch, CallbackInfo callback) {
		if (Minecraft12110Freelook.INSTANCE.turn(this, yaw, pitch)) callback.cancel();
	}
}
