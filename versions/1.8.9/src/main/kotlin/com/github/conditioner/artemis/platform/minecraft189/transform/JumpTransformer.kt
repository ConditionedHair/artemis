package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode

/** Observe the actual jump implementation, not a space press or an airborne-state transition. */
@Hook("net/minecraft/entity/EntityLivingBase")
class JumpTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "jump", desc = "()V")
		fun patchJump(method: MethodNode) {
			method.instructions.filter { it.opcode == Opcodes.RETURN }.forEach {
				method.instructions.insertBefore(
					it,
					InsnList().apply {
						add(VarInsnNode(Opcodes.ALOAD, 0))
						add(
							MethodInsnNode(
								Opcodes.INVOKESTATIC,
								Type.getInternalName(JumpTransformer::class.java),
								"onJump",
								"(Ljava/lang/Object;)V",
								false,
							)
						)
					}
				)
			}
		}

		@JvmStatic
		fun onJump(entity: Any?) {
			KeystrokesInput.onJump(entity)
		}
	}
}
