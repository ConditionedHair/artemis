package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseMotionInput
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

/** Capture exactly the physical deltas Minecraft read, before sensitivity or pitch clamping. */
@Hook("net/minecraft/util/MouseHelper")
class MouseMotionTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "mouseXYChange", desc = "()V")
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
