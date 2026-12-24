package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.PlayerAttackEvent
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.impl.reach.ReachDistanceHud

@Hook("net/minecraft/client/multiplayer/MultiPlayerGameMode")
internal object MultiPlayerGameModeInjector : Injector() {
	@JvmStatic
	@Inject("attack", "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V", At("HEAD"))
	fun attack(mode: Any, attacker: Any, victim: Any) {
		if (ModRegistry.findMods<ReachDistanceHud>().isNotEmpty()) PlayerAttackEvent(victim, attacker).call()
	}
}
