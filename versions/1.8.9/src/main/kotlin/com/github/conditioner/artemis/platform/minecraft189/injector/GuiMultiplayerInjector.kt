package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Deletion
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Lists

@Hook("net/minecraft/client/gui/GuiMultiplayer")
internal object GuiMultiplayerInjector : Injector() {
	@JvmStatic
	@Inject("actionPerformed", "(Lnet/minecraft/client/gui/GuiButton;)V", At("HEAD"), Effect.SKIP)
	fun holdStarted(screen: Any, button: Any): Boolean = Minecraft189Deletion.begin(button)

	@JvmStatic
	@Inject("handleMouseInput", "()V", At("HEAD"), Effect.SKIP)
	fun playClicked(screen: Any): Boolean = Minecraft189Lists.playClicked(screen)
}
