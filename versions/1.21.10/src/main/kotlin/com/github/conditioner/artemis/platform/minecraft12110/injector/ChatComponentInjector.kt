package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/components/ChatComponent")
internal object ChatComponentInjector : Injector() {
	private val shadowed = listOf("net/minecraft/util/FormattedCharSequence", "net/minecraft/network/chat/Component")

	@Modify("*", "()V")
	fun patchDrawText(method: MethodNode) {
		for (text in shadowed) {
			val withShadow = "(Lnet/minecraft/client/gui/Font;L$text;IIIZ)V"
			for (draw in method.callsTo(hookSymbols, GUI_GRAPHICS, "drawString", "(Lnet/minecraft/client/gui/Font;L$text;III)V")) {
				method.instructions.insertBefore(draw, callback("chatTextShadow", "()Z"))
				draw.name = hookSymbols.method(GUI_GRAPHICS, "drawString", withShadow)
				draw.desc = hookSymbols.descriptor(withShadow)
			}
		}
	}

	@JvmStatic
	fun chatTextShadow(): Boolean = OptimizationsMod.instance?.shouldDrawTextShadow ?: true
}
