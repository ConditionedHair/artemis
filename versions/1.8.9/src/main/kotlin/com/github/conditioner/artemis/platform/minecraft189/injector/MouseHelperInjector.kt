package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Input
import net.minecraft.util.MouseHelper
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/util/MouseHelper")
internal object MouseHelperInjector : Injector() {
	@Modify("mouseXYChange", "()V")
	fun patchMouseXYChange(method: MethodNode) {
		method.instructions.filter { it.opcode == RETURN }.forEach { exit ->
			method.instructions.insertBefore(exit, InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				add(callback("captureMotion", "(Ljava/lang/Object;)V"))
			})
		}
	}

	@JvmStatic
	fun captureMotion(helper: Any) {
		val mouse = helper as MouseHelper
		Minecraft189Input.recordMotion(mouse.deltaX.toDouble(), -mouse.deltaY.toDouble())
	}
}
