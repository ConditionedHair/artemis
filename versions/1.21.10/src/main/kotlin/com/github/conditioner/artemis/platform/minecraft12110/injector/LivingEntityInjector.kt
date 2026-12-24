package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput

@Hook("net/minecraft/world/entity/LivingEntity")
internal object LivingEntityInjector : Injector() {
	@JvmStatic
	@Inject("jumpFromGround", "()V", At("HEAD"))
	fun jump(entity: Any) = KeystrokesInput.onJump(entity)
}
