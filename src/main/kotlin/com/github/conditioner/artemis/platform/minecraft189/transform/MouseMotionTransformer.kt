package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mod.impl.mousestrokes.MouseMotionInput
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode

/** Capture exactly the physical deltas Minecraft read, before sensitivity or pitch clamping. */
@Hook("net/minecraft/util/MouseHelper")
class MouseMotionTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "mouseXYChange", desc = "()V")
		fun patchMouseXYChange(method: MethodNode) {
			for (instruction in method.instructions.toArray()) {
				if (instruction.opcode != Opcodes.RETURN) continue
				val hook = InsnList()
				hook.add(VarInsnNode(Opcodes.ALOAD, 0))
				hook.add(
					MethodInsnNode(
						Opcodes.INVOKESTATIC,
						MouseMotionInput::class.java.name.replace('.', '/'),
						"capture",
						"(Ljava/lang/Object;)V",
						false,
					)
				)
				method.instructions.insertBefore(instruction, hook)
			}
		}
	}
}
