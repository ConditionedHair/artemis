package com.github.conditioner.artemis.platform.minecraft12110.mixin;

import com.github.conditioner.artemis.event.EventManager;
import com.github.conditioner.artemis.event.impl.PlayerAttackEvent;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {
	@Inject(method = "attack", at = @At("HEAD"))
	private void artemis$attacked(Player attacker, Entity victim, CallbackInfo callback) {
		EventManager.INSTANCE.call(new PlayerAttackEvent(victim, attacker));
	}
}
