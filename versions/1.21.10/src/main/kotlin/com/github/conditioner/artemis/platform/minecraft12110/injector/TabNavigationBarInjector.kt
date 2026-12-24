package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.injection.redirect
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/components/tabs/TabNavigationBar")
internal object TabNavigationBarInjector : Injector() {
	private const val LINE_DESC =
		"(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"

	@Modify("render", RENDER_WIDGET_DESC)
	fun patchRender(method: MethodNode) {
		if (hasCallback(method, "drawLine")) return
		val lines = method.callsTo(hookSymbols, GUI_GRAPHICS, "blit", LINE_DESC, expected = 2)
		method.redirect(lines, callback("drawLine", "($ANY$ANY${ANY}IIFFIIII)V"))
	}

	@JvmStatic
	@Inject("render", RENDER_WIDGET_DESC, At("HEAD"))
	fun drawBar(bar: Any, graphics: Any) = Minecraft12110Lists.drawTabBar(bar, graphics)

	@JvmStatic
	fun drawLine(
		graphics: Any,
		pipeline: Any,
		texture: Any,
		x: Int,
		y: Int,
		u: Float,
		v: Float,
		width: Int,
		height: Int,
		textureWidth: Int,
		textureHeight: Int,
	) =
		Minecraft12110Lists.drawTabLine(
			graphics, pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight,
		)
}
