package com.github.conditioner.artemis.instrumentation

import com.github.conditioner.artemis.agent.OptiFineWindowTransformer
import org.junit.Assert.*
import org.junit.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.analysis.Analyzer
import org.objectweb.asm.tree.analysis.BasicVerifier

class OptiFineWindowTest {
    @Test
    fun macSkipsPostCreationResizeTogglesWithoutBreakingTheOperandStack() {
        val node = transform(true)
        for (method in node.methods) {
            val calls = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
            val expected = if (method.name == "checkDisplayMode") emptyList() else listOf("update")
            assertEquals(expected, calls.map { it.name })
            Analyzer(BasicVerifier()).analyze(node.name, method)
        }
    }

    @Test
    fun otherPlatformsKeepOptiFineWindowBehaviour() {
        val node = transform(false)
        for (method in node.methods) {
            val calls = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
            assertEquals(listOf("setResizable", "setResizable", "update"), calls.map { it.name })
        }
    }

    @Test
    fun unrelatedClassesAreNotParsed() {
        assertNull(
            OptiFineWindowTransformer(true)
                .transform(null, "other/Config", null, null, byteArrayOf(1))
        )
    }

    private fun transform(mac: Boolean): ClassNode {
        val writer = ClassWriter(0)
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "Config", null, "java/lang/Object", null)
        for (name in listOf("checkDisplaySettings", "checkDisplayMode")) {
            val method =
                writer.visitMethod(
                    Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
                    name,
                    "()V",
                    null,
                    null,
                )
            method.visitCode()
            for (value in listOf(Opcodes.ICONST_0, Opcodes.ICONST_1)) {
                method.visitInsn(value)
                method.visitMethodInsn(
                    Opcodes.INVOKESTATIC,
                    "org/lwjgl/opengl/Display",
                    "setResizable",
                    "(Z)V",
                    false,
                )
            }
            method.visitMethodInsn(
                Opcodes.INVOKESTATIC,
                "org/lwjgl/opengl/Display",
                "update",
                "()V",
                false,
            )
            method.visitInsn(Opcodes.RETURN)
            method.visitMaxs(1, 0)
            method.visitEnd()
        }
        writer.visitEnd()
        val patch = OptiFineWindowTransformer(mac)
        val original = writer.toByteArray()
        val bytes = patch.transform(null, "Config", null, null, original) ?: original
        return ClassNode().also { ClassReader(bytes).accept(it, 0) }
    }
}
