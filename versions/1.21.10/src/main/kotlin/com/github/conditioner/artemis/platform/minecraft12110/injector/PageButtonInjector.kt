package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Controls

@Hook("net/minecraft/client/gui/screens/inventory/PageButton")
internal object PageButtonInjector : Injector() {
	@JvmStatic
	@Inject("renderWidget", RENDER_WIDGET_DESC, At("HEAD"), Effect.SKIP)
	fun drawPage(widget: Any, graphics: Any): Boolean = Minecraft12110Controls.drawPage(widget, graphics)
}
