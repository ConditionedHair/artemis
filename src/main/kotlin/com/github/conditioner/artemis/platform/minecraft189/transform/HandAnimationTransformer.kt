package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.feature.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.reflection.ClassAccess
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Redirects the first four first-person item transforms to the legacy swing policy. */
@Hook("bfn")
open class HandAnimationTransformer : ClassTransformer() {
    companion object {
        @JvmStatic
        @Patch(name = "a", desc = "(F)V")
        fun patchFirstPersonItem(method: MethodNode) {
            var replacedCalls = 0
            var transformMethod = "b"
            val mappings = ArtemisClient.mappings
            if (mappings != null) {
                val rendererMapping = mappings.getClassMappingFromObf("bfn")!!
                transformMethod =
                    rendererMapping
                        .getMethodMappingFromObf(transformMethod, "(FF)V")!!
                        .methodNameDeobf
            }
            for (instruction in method.instructions.toArray()) {
                if (
                    replacedCalls < 4 &&
                        instruction is MethodInsnNode &&
                        instruction.name == transformMethod &&
                        instruction.desc == "(FF)V"
                ) {
                    val insertionPoint = instruction.previous.previous.previous.previous
                    method.instructions.remove(instruction.previous.previous.previous)
                    method.instructions.remove(instruction.previous.previous)
                    method.instructions.remove(instruction.previous)
                    method.instructions.remove(instruction)
                    val replacement = InsnList()
                    replacement.add(VarInsnNode(ALOAD, 0))
                    replacement.add(VarInsnNode(FLOAD, 2))
                    replacement.add(VarInsnNode(FLOAD, 4))
                    replacement.add(
                        MethodInsnNode(
                            INVOKESTATIC,
                            HandAnimationTransformer::class.java.name.replace('.', '/'),
                            "applyFirstPersonTransform",
                            "(Ljava/lang/Object;FF)V",
                            false,
                        )
                    )
                    method.instructions.insert(insertionPoint, replacement)
                    replacedCalls++
                }
            }
        }

        /**
         * Calls the vanilla transform, retaining swing progress only for enabled legacy block
         * hitting.
         */
        @JvmStatic
        fun applyFirstPersonTransform(renderer: Any?, equipProgress: Float, swingProgress: Float) {
            val settings = LegacyAnimationsMod.instance!!.settings
            var rendererClass = "bfn"
            var transformMethod = "b"
            val mappings = ArtemisClient.mappings
            if (mappings != null) {
                val rendererMapping = mappings.getClassMappingFromObf("bfn")!!
                rendererClass = rendererMapping.classNameDeobf.replace('/', '.')
                transformMethod =
                    rendererMapping.getMethodMappingFromObf("b", "(FF)V")!!.methodNameDeobf
            }
            val appliedSwing =
                if (settings.getInt("oldblockhit") == 1 && settings.getBoolean("enabled"))
                    swingProgress
                else 0.0F
            ClassAccess.getAccess(rendererClass)!!.getMethod(
                    transformMethod,
                    Float::class.javaPrimitiveType!!,
                    Float::class.javaPrimitiveType!!,
                )!!
                .invoke(renderer, equipProgress, appliedSwing)
        }
    }
}
