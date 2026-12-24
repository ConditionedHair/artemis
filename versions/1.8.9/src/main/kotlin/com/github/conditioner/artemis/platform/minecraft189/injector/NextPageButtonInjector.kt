package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Controls

@Hook("net/minecraft/client/gui/GuiScreenBook\$NextPageButton")
internal object NextPageButtonInjector : Injector() {
	@JvmStatic
	@Inject("drawButton", DRAW_BUTTON_DESC, At("HEAD"), Effect.SKIP)
	fun drawPage(button: Any, minecraft: Any, mouseX: Int, mouseY: Int): Boolean = Minecraft189Controls.drawPage(button, mouseX, mouseY)
}
