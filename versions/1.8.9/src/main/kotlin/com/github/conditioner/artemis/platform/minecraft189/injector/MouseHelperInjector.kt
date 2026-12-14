package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseMotionInput
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

/** Capture exactly the physical deltas Minecraft read, before sensitivity or pitch clamping. */
@Hook("net/minecraft/util/MouseHelper")
class MouseHelperInjector : Injector() {
	companion object {
		@JvmStatic
		@Modify(name = "mouseXYChange", desc = "()V")
		fun patchMouseXYChange(method: MethodNode) {
			method.instructions
				.filter { it.opcode == RETURN }
				.forEach {
					method.instructions.insertBefore(it, InsnList().apply {
						add(VarInsnNode(ALOAD, 0))
						add(
							MethodInsnNode(
								INVOKESTATIC,
								Type.getInternalName(MouseMotionInput::class.java),
								"capture",
								"(Ljava/lang/Object;)V",
								false,
							)
						)
					})
				}
		}
	}
}
