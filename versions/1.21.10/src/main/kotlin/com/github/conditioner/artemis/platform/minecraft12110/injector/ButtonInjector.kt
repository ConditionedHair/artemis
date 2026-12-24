package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Deletion

@Hook("net/minecraft/client/gui/components/Button")
internal object ButtonInjector : Injector() {
	@JvmStatic
	@Inject("onPress", "(Lnet/minecraft/client/input/InputWithModifiers;)V", At("HEAD"), Effect.SKIP)
	fun holdStarted(button: Any, input: Any): Boolean = Minecraft12110Deletion.begin(button, input)
}
