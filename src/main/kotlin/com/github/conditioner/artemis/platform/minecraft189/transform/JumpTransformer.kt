package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.feature.keystrokes.KeystrokesInput
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode

/** Observe the actual jump implementation, not a space press or an airborne-state transition. */
@Hook("pr")
class JumpTransformer : ClassTransformer() {
    companion object {
        @JvmStatic
        @Patch(name = "bF", desc = "()V")
        fun patchJump(method: MethodNode) {
            for (instruction in method.instructions.toArray()) {
                if (instruction.opcode != Opcodes.RETURN) continue
                val hook = InsnList()
                hook.add(VarInsnNode(Opcodes.ALOAD, 0))
                hook.add(
                    MethodInsnNode(
                        Opcodes.INVOKESTATIC,
                        JumpTransformer::class.java.name.replace('.', '/'),
                        "onJump",
                        "(Ljava/lang/Object;)V",
                        false,
                    )
                )
                method.instructions.insertBefore(instruction, hook)
            }
        }

        @JvmStatic
        fun onJump(entity: Any?) {
            KeystrokesInput.onJump(entity)
        }
    }
}
