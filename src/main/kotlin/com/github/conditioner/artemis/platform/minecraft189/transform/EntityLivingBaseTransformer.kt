package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Makes the local player use Entity's immediate look-vector calculation. */
@Hook("pr")
open class EntityLivingBaseTransformer : ClassTransformer() {
    companion object {
        @JvmStatic
        @Patch(name = "d", desc = "(F)Laui;")
        fun patchPlayerLookVector(method: MethodNode) {
            var clientPlayerClass = "bew"
            var entityClass = "pk"
            val mappings = ArtemisClient.mappings
            if (mappings != null) {
                clientPlayerClass =
                    mappings.getClassMappingFromObf(clientPlayerClass)!!.classNameDeobf
                entityClass = mappings.getClassMappingFromObf(entityClass)!!.classNameDeobf
            }
            val immediatePlayerLook = InsnList()
            immediatePlayerLook.add(VarInsnNode(ALOAD, 0))
            immediatePlayerLook.add(TypeInsnNode(INSTANCEOF, clientPlayerClass))
            val vanillaLook = LabelNode()
            immediatePlayerLook.add(JumpInsnNode(IFEQ, vanillaLook))
            immediatePlayerLook.add(VarInsnNode(ALOAD, 0))
            immediatePlayerLook.add(VarInsnNode(FLOAD, 1))
            immediatePlayerLook.add(
                MethodInsnNode(INVOKESPECIAL, entityClass, method.name, method.desc, false)
            )
            immediatePlayerLook.add(InsnNode(ARETURN))
            immediatePlayerLook.add(vanillaLook)
            method.instructions.insert(immediatePlayerLook)
        }
    }
}
