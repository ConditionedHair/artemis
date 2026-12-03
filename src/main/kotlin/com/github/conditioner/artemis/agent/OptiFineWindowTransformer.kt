package com.github.conditioner.artemis.agent

import java.lang.instrument.ClassFileTransformer
import java.security.ProtectionDomain
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.MethodInsnNode

/** Installed in premain, before OptiFine can enter its display initialisation code. */
class OptiFineWindowTransformer(
    private val mac: Boolean = System.getProperty("os.name").startsWith("Mac", ignoreCase = true)
) : ClassFileTransformer {
    override fun transform(
        loader: ClassLoader?,
        name: String?,
        type: Class<*>?,
        domain: ProtectionDomain?,
        bytes: ByteArray,
    ): ByteArray? {
        if (!mac || name != "Config") return null
        val node = ClassNode()
        ClassReader(bytes).accept(node, 0)
        var changed = false
        for (method in node.methods) {
            if (method.name == "checkDisplayMode" && method.desc == "()V") {
                // OptiFine's extra mode/vsync/update sequence also leaves a blank drawable on
                // modern macOS. Let Minecraft manage window/fullscreen transitions instead.
                // OptiFine-specific fullscreen resolution overrides are deliberately disabled.
                method.instructions.clear()
                method.tryCatchBlocks.clear()
                method.localVariables?.clear()
                method.instructions.add(InsnNode(Opcodes.RETURN))
                changed = true
                continue
            }
            if (method.desc != "()V" || method.name != "checkDisplaySettings") continue
            for (instruction in method.instructions.toArray()) {
                if (
                    instruction is MethodInsnNode &&
                        instruction.opcode == Opcodes.INVOKESTATIC &&
                        instruction.owner == "org/lwjgl/opengl/Display" &&
                        instruction.name == "setResizable" &&
                        instruction.desc == "(Z)V"
                ) {
                    // OptiFine's false/true toggles modify AppKit geometry off the main thread.
                    // Keep Minecraft's initial window flags and consume the boolean argument.
                    method.instructions.set(instruction, InsnNode(Opcodes.POP))
                    changed = true
                }
            }
        }
        if (!changed) return null
        return ClassWriter(ClassWriter.COMPUTE_MAXS).also(node::accept).toByteArray()
    }
}
