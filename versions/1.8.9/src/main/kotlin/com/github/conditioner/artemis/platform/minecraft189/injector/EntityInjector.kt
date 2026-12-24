package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.PlayerAttackEvent
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector

@Hook("net/minecraft/entity/Entity")
internal object EntityInjector : Injector() {
	@JvmStatic
	@Inject("hitByEntity", "(Lnet/minecraft/entity/Entity;)Z", At("HEAD"))
	fun onHitByEntity(victim: Any?, attacker: Any?) {
		PlayerAttackEvent(victim, attacker).call()
	}
}
