package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EnderChestTracker

@Hook("net/minecraft/client/gui/inventory/GuiContainer")
internal object GuiContainerInjector : Injector() {
	@JvmStatic
	@Inject("onGuiClosed", "()V", At("HEAD"))
	fun onClose(screen: Any) {
		Minecraft189EnderChestTracker.onClose(screen)
	}
}
