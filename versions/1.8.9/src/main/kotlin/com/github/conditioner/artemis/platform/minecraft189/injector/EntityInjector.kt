package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.PlayerAttackEvent
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.impl.reach.ReachDistanceHud

@Hook("net/minecraft/entity/Entity")
internal object EntityInjector : Injector() {
	@JvmStatic
	@Inject("hitByEntity", "(Lnet/minecraft/entity/Entity;)Z", At("HEAD"))
	fun onHitByEntity(victim: Any?, attacker: Any?) {
		if (ModRegistry.findMods<ReachDistanceHud>().isNotEmpty()) {
			PlayerAttackEvent(victim, attacker).call()
		}
	}
}
