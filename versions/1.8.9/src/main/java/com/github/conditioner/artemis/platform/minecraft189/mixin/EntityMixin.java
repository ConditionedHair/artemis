package com.github.conditioner.artemis.platform.minecraft189.mixin;

import com.github.conditioner.artemis.event.EventManager;
import com.github.conditioner.artemis.event.impl.PlayerAttackEvent;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityMixin {
	@Inject(method = "hitByEntity", at = @At("HEAD"))
	private void artemis$attacked(Entity attacker, CallbackInfoReturnable<Boolean> callback) {
		EventManager.INSTANCE.call(new PlayerAttackEvent(this, attacker));
	}
}
