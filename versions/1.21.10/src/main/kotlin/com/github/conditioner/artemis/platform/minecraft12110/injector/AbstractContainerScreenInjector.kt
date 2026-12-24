package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.ContainerCloseEvent
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector

@Hook("net/minecraft/client/gui/screens/inventory/AbstractContainerScreen")
internal object AbstractContainerScreenInjector : Injector() {
	@JvmStatic
	@Inject("removed", "()V", At("HEAD"))
	fun containerClosed(screen: Any) = ContainerCloseEvent(screen).call()
}
