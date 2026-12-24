package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.injection.redirect
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Lists
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/components/AbstractScrollArea")
internal object AbstractScrollAreaInjector : Injector() {
	@Modify("renderScrollbar", "(Lnet/minecraft/client/gui/GuiGraphics;II)V")
	fun patchRenderScrollbar(method: MethodNode) {
		if (hasCallback(method, "drawScrollSprite")) return
		val sprites = method.callsTo(hookSymbols, GUI_GRAPHICS, "blitSprite", SPRITE_DESC, expected = 2)
		sprites.forEach { method.instructions.insertBefore(it, VarInsnNode(ALOAD, 0)) }
		method.redirect(sprites, callback("drawScrollSprite", "($ANY$ANY${ANY}IIII$ANY)V"))
	}

	@JvmStatic
	fun drawScrollSprite(
		graphics: Any,
		pipeline: Any,
		sprite: Any,
		x: Int,
		y: Int,
		width: Int,
		height: Int,
		area: Any,
	) = Minecraft12110Lists.drawScrollSprite(graphics, pipeline, sprite, x, y, width, height, area)
}
