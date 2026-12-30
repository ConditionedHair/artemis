package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.event.EventManager;
import com.github.conditioner.artemis.event.impl.PlayerJumpEvent;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Inject(method = "jumpFromGround", at = @At("HEAD"))
	private void artemis$jumped(CallbackInfo callback) {
		EventManager.INSTANCE.call(new PlayerJumpEvent(this));
	}
}
