package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.feature.chat.ChatOptimizationsMod
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.instrumentation.Transformer
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Injects the chat background and text-shadow switches without changing chat layout. */
@Hook("avt")
open class ChatRendererTransformer : ClassTransformer() {
    companion object {
        @JvmStatic
        @Patch(name = "a", desc = "(I)V")
        fun patchChatRendering(method: MethodNode) {
            var patchedBackground = false
            var drawStringMethod = "a"
            var drawStringWithShadowFlagMethod = "a"
            var shadowFlagDescriptor = "(Ljava/lang/String;FFIZ)I"
            val mappings = ArtemisClient.mappings
            if (mappings != null) {
                drawStringMethod =
                    mappings
                        .getClassMappingFromObf("avn")!!
                        .getMethodMappingFromObf("a", "(Ljava/lang/String;FFI)I")!!
                        .methodNameDeobf
                drawStringWithShadowFlagMethod =
                    mappings
                        .getClassMappingFromObf("avn")!!
                        .getMethodMappingFromObf("a", "(Ljava/lang/String;FFIZ)I")!!
                        .methodNameDeobf
                shadowFlagDescriptor =
                    Transformer.mapMethodDescriptor(shadowFlagDescriptor, mappings)
            }
            for (instruction in method.instructions.toArray()) {
                if (
                    instruction is IntInsnNode &&
                        instruction.opcode == BIPUSH &&
                        instruction.operand == 24 &&
                        !patchedBackground
                ) {
                    val backgroundMultiplier = InsnList()
                    backgroundMultiplier.add(
                        MethodInsnNode(
                            INVOKESTATIC,
                            ChatRendererTransformer::class.java.name.replace('.', '/'),
                            "getChatBackgroundScalar",
                            "()I",
                            false,
                        )
                    )
                    backgroundMultiplier.add(InsnNode(IMUL))
                    method.instructions.insert(instruction, backgroundMultiplier)
                    patchedBackground = true
                }
                if (
                    instruction is MethodInsnNode &&
                        instruction.name == drawStringMethod &&
                        instruction.desc == "(Ljava/lang/String;FFI)I"
                ) {
                    instruction.name = drawStringWithShadowFlagMethod
                    instruction.desc = shadowFlagDescriptor
                    method.instructions.insertBefore(
                        instruction,
                        MethodInsnNode(
                            INVOKESTATIC,
                            ChatRendererTransformer::class.java.name.replace('.', '/'),
                            "shouldDrawTextShadow",
                            "()Z",
                            false,
                        ),
                    )
                }
            }
        }

        /** Zero suppresses the background alpha; one leaves vanilla alpha intact. */
        @get:JvmStatic
        val chatBackgroundScalar: Int
            get() =
                if (
                    ChatOptimizationsMod.instance!!.settings.getInt("chatbackground") == 0 &&
                        ChatOptimizationsMod.instance!!.settings.getBoolean("enabled")
                )
                    0
                else 1

        @JvmStatic
        fun shouldDrawTextShadow(): Boolean =
            ChatOptimizationsMod.instance!!.settings.getInt("textshadow") != 0 ||
                !ChatOptimizationsMod.instance!!.settings.getBoolean("enabled")
    }
}
