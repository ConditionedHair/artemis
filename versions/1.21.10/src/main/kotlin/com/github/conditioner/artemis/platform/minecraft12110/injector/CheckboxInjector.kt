package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Controls
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/components/Checkbox")
internal object CheckboxInjector : Injector() {
	private const val GUI_GRAPHICS = "net/minecraft/client/gui/GuiGraphics"
	private const val BLIT_DESC = "(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/ResourceLocation;IIIII)V"
	private const val ANY = "Ljava/lang/Object;"

	@Modify("renderWidget", RENDER_WIDGET_DESC)
	fun patchRenderWidget(method: MethodNode) {
		if (hasCallback(method, "drawCheckbox")) return
		val blits = method.callsTo(hookSymbols, GUI_GRAPHICS, "blitSprite", BLIT_DESC)
		check(blits.size == 1) { "Checkbox.renderWidget draws ${blits.size} sprites, expected one" }
		method.instructions.insertBefore(blits.single(), VarInsnNode(ALOAD, 0))
		method.instructions.set(blits.single(), callback("drawCheckbox", "($ANY$ANY${ANY}IIIII$ANY)V"))
	}

	@JvmStatic
	fun drawCheckbox(
		graphics: Any,
		pipeline: Any,
		sprite: Any,
		x: Int,
		y: Int,
		width: Int,
		height: Int,
		color: Int,
		widget: Any,
	) = Minecraft12110Controls.drawCheckbox(graphics, pipeline, sprite, x, y, width, height, color, widget)
}
