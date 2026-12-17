package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Chat lines and the queued-message indicator draw through GuiGraphics.drawString's implicit-shadow
 * overloads. Each becomes the explicit-shadow overload, with the flag read from Chat Optimizations.
 * Every method is scanned because the line text is drawn inside a render lambda.
 */
@Hook("net/minecraft/client/gui/components/ChatComponent")
internal object ChatComponentInjector : Injector() {
	private val shadowed = setOf("(Lgda;Lbes;III)V", "(Lgda;Lxx;III)V")

	@Modify("*")
	fun patchDrawText(method: MethodNode) {
		for (draw in method.instructions.toArray().filterIsInstance<MethodInsnNode>()) {
			if (draw.owner != "gdd" || draw.name != "b" || draw.desc !in shadowed) continue
			method.instructions.insertBefore(draw, callback("chatTextShadow", "()Z"))
			draw.name = "a"
			draw.desc = draw.desc.replace("III)V", "IIIZ)V")
		}
	}

	@JvmStatic
	fun chatTextShadow(): Boolean = OptimizationsMod.instance?.shouldDrawTextShadow ?: true
}
