package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.feature.keystrokes.KeystrokesInput
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

/** Observe each consumed raw input event once without changing existing UI event delivery. */
internal object KeystrokesInputHooks {
    fun patch(method: MethodNode) {
        for (instruction in method.instructions.toArray()) {
            if (
                instruction !is MethodInsnNode ||
                    instruction.opcode != Opcodes.INVOKESTATIC ||
                    instruction.owner !in
                        listOf("org/lwjgl/input/Mouse", "org/lwjgl/input/Keyboard") ||
                    instruction.name != "next" ||
                    instruction.desc != "()Z"
            )
                continue
            instruction.name =
                if (instruction.owner == "org/lwjgl/input/Mouse") "nextMouseEvent"
                else "nextKeyboardEvent"
            instruction.owner = KeystrokesInput::class.java.name.replace('.', '/')
        }
    }
}
