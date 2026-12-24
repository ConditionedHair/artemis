package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Widgets

@Hook(GUI_GRAPHICS)
internal object GuiGraphicsInjector : Injector() {
	private const val BLIT_SPRITE_DESC =
		"(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIIII)V"

	@JvmStatic
	@Inject("blitSprite", BLIT_SPRITE_DESC, At("HEAD"), Effect.SKIP)
	fun drawSprite(graphics: Any, pipeline: Any, sprite: Any, x: Int, y: Int, width: Int, height: Int): Boolean =
		Minecraft12110Widgets.drawSprite(graphics, sprite, x, y, width, height)
}
