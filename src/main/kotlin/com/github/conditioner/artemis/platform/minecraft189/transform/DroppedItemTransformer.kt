package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.feature.itemphysics.ItemPhysicsMod
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.entity.Entity
import net.minecraft.entity.item.EntityItem
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Replaces the dropped-item translation and rotation, leaving model rendering intact. */
@Hook("bjf")
open class DroppedItemTransformer : ClassTransformer() {
    companion object {
        @JvmStatic
        @Patch(name = "a", desc = "(Luz;DDDFLboq;)I")
        fun patchItemTransform(method: MethodNode) {
            var foundTranslation = false
            var foundRotation = false
            var insertionPoint: AbstractInsnNode? = null
            var rotateMethod = "b"
            val mappings = ArtemisClient.mappings
            if (mappings != null)
                rotateMethod =
                    mappings
                        .getClassMappingFromObf("bfl")!!
                        .getMethodMappingFromObf(rotateMethod, "(FFFF)V")!!
                        .methodNameDeobf
            for (instruction in method.instructions.toArray()) {
                if (foundRotation) continue
                if (!foundTranslation) {
                    if (
                        instruction is VarInsnNode &&
                            instruction.opcode == DLOAD &&
                            instruction.`var` == 2
                    ) {
                        foundTranslation = true
                        insertionPoint = instruction.previous
                    }
                } else {
                    if (
                        instruction is MethodInsnNode &&
                            instruction.name == rotateMethod &&
                            instruction.desc == "(FFFF)V"
                    )
                        foundRotation = true
                    method.instructions.remove(instruction)
                }
            }
            val replacement = InsnList()
            replacement.add(VarInsnNode(ALOAD, 1))
            replacement.add(VarInsnNode(DLOAD, 2))
            replacement.add(VarInsnNode(DLOAD, 4))
            replacement.add(VarInsnNode(FLOAD, 16))
            replacement.add(VarInsnNode(DLOAD, 6))
            replacement.add(VarInsnNode(FLOAD, 15))
            replacement.add(VarInsnNode(FLOAD, 8))
            replacement.add(
                MethodInsnNode(
                    INVOKESTATIC,
                    DroppedItemTransformer::class.java.name.replace('.', '/'),
                    "applyItemTransform",
                    "(Ljava/lang/Object;DDFDFF)V",
                    false,
                )
            )
            method.instructions.insertBefore(insertionPoint, replacement)
        }

        /**
         * Applies custom physics or the original bobbing transform within the caller's matrix
         * scope.
         */
        @JvmStatic
        fun applyItemTransform(
            itemEntity: Any?,
            x: Double,
            y: Double,
            groundScaleY: Float,
            z: Double,
            bobOffset: Float,
            partialTicks: Float,
        ) {
            if (ItemPhysicsMod.instance!!.settings.getBoolean("enabled")) {
                val entity = itemEntity as Entity
                GlStateManager.translate(x, y + 0.01F * groundScaleY, z)
                GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F)
                if (!entity.onGround)
                    GlStateManager.rotate(
                        bobOffset * 5000.0F,
                        entity.motionY.toFloat(),
                        entity.motionX.toFloat(),
                        0.0F,
                    )
            } else {
                val entity = itemEntity as EntityItem
                GlStateManager.translate(x, y + bobOffset + 0.25F * groundScaleY, z)
                val rotationDegrees =
                    ((entity.age + partialTicks) / 20.0F + entity.hoverStart) *
                        (180.0F / Math.PI.toFloat())
                GlStateManager.rotate(rotationDegrees, 0.0F, 1.0F, 0.0F)
            }
        }
    }
}
