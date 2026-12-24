package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110EnderChestTracker

@Hook("net/minecraft/client/gui/screens/inventory/AbstractContainerScreen")
internal object AbstractContainerScreenInjector : Injector() {
	@JvmStatic
	@Inject("removed", "()V", At("HEAD"))
	fun containerClosed(screen: Any) = Minecraft12110EnderChestTracker.onClose(screen)
}
