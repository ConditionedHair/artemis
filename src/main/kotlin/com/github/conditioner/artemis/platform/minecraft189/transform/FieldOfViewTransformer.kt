package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.feature.fieldofview.FieldOfViewMod
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.platform.GameVersion
import net.minecraft.client.Minecraft
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Replaces only the vanilla sprint-FOV calculation in the 1.8.9 renderer. */
@Hook("bfk")
open class FieldOfViewTransformer : ClassTransformer() {
    companion object {
        private var previousFov = 0.0
        private var previousCheckTime = 0L

        @JvmStatic
        @Patch(name = "a", desc = "(FZ)F")
        fun patchFovCalculation(method: MethodNode) {
            var foundFovLoad = false
            var removingVanillaCalculation = false
            var replacementComplete = false
            var insertionPoint: AbstractInsnNode? = null
            for (instruction in method.instructions.toArray()) {
                if (replacementComplete) continue
                if (!foundFovLoad) {
                    if (
                        instruction is VarInsnNode &&
                            instruction.opcode == FLOAD &&
                            instruction.`var` == 4
                    ) {
                        foundFovLoad = true
                        insertionPoint = instruction.previous
                    }
                } else {
                    if (
                        !removingVanillaCalculation &&
                            instruction is VarInsnNode &&
                            instruction.opcode == ALOAD &&
                            instruction.`var` == 0
                    ) {
                        removingVanillaCalculation = true
                        method.instructions.remove(instruction.previous)
                    }
                    if (removingVanillaCalculation) {
                        if (
                            instruction is VarInsnNode &&
                                instruction.opcode == FSTORE &&
                                instruction.`var` == 4
                        )
                            replacementComplete = true
                        method.instructions.remove(instruction)
                    }
                }
            }
            if (insertionPoint == null || !replacementComplete) {
                throw IllegalStateException(
                    "Cannot locate the 1.8.9 FOV computation in " + method.name + method.desc
                )
            }
            var rendererClass = "bfk"
            var previousMultiplierField = "y"
            var currentMultiplierField = "x"
            val mappings = ArtemisClient.mappings
            if (mappings != null) {
                val rendererMapping = mappings.getClassMappingFromObf(rendererClass)!!
                rendererClass = rendererMapping.classNameDeobf
                previousMultiplierField =
                    rendererMapping.getFieldMappingFromObf(previousMultiplierField)!!.fieldNameDeobf
                currentMultiplierField =
                    rendererMapping.getFieldMappingFromObf(currentMultiplierField)!!.fieldNameDeobf
            }
            val replacement = InsnList()
            replacement.add(VarInsnNode(FLOAD, 4))
            replacement.add(VarInsnNode(ALOAD, 0))
            replacement.add(FieldInsnNode(GETFIELD, rendererClass, previousMultiplierField, "F"))
            replacement.add(VarInsnNode(ALOAD, 0))
            replacement.add(FieldInsnNode(GETFIELD, rendererClass, currentMultiplierField, "F"))
            replacement.add(VarInsnNode(FLOAD, 1))
            replacement.add(
                MethodInsnNode(
                    INVOKESTATIC,
                    FieldOfViewTransformer::class.java.name.replace('.', '/'),
                    "calculateFov",
                    "(FFFF)F",
                    false,
                )
            )
            replacement.add(VarInsnNode(FSTORE, 4))
            method.instructions.insert(insertionPoint, replacement)
        }

        /**
         * Uses the custom sprint multiplier when enabled, otherwise vanilla frame interpolation.
         */
        @JvmStatic
        fun calculateFov(
            baseFov: Float,
            previousMultiplier: Float,
            currentMultiplier: Float,
            partialTicks: Float,
        ): Float {
            if (
                FieldOfViewMod.instance!!.settings.getInt("customizablefov") == 1 &&
                    FieldOfViewMod.instance!!.settings.getBoolean("enabled")
            ) {
                var targetFov = baseFov.toDouble()
                if (
                    ArtemisClient.version == GameVersion.ONE_EIGHT_NINE &&
                        Minecraft.getMinecraft().thePlayer.isSprinting
                ) {
                    targetFov *= FieldOfViewMod.instance!!.settings.getDouble("sprintfov")
                }
                val smoothedFov =
                    previousFov +
                        (targetFov - previousFov) /
                            (80.0 * (System.currentTimeMillis() - previousCheckTime + 1L))
                previousCheckTime = System.currentTimeMillis()
                previousFov = smoothedFov
                return smoothedFov.toFloat()
            }
            return baseFov *
                (previousMultiplier + (currentMultiplier - previousMultiplier) * partialTicks)
        }
    }
}
