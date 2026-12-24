package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Controls

@Hook("net/minecraft/client/gui/GuiControls")
internal object GuiControlsInjector : Injector() {
	@JvmStatic
	@Inject("drawScreen", "(IIF)V", At("RETURN"))
	fun drawPendingTooltip(screen: Any, mouseX: Int, mouseY: Int) = Minecraft189Controls.drawPendingTooltip(mouseX, mouseY)
}
