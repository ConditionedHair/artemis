package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists

@Hook("net/minecraft/client/gui/screens/inventory/tooltip/TooltipRenderUtil")
internal object TooltipRenderUtilInjector : Injector() {
	@JvmStatic
	@Inject("renderTooltipBackground", "(Lnet/minecraft/client/gui/GuiGraphics;IIIILnet/minecraft/resources/ResourceLocation;)V", At("HEAD"), Effect.SKIP)
	fun drawTooltip(graphics: Any, x: Int, y: Int, width: Int, height: Int, style: Any?): Boolean =
		style == null && Minecraft12110Lists.drawTooltip(graphics, x, y, width, height)
}
