package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.feature.reach.PlayerAttackEvent
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode

@Hook("pk")
open class AttackDistanceTransformer : ClassTransformer() {
    companion object {
        @JvmStatic
        @Patch(name = "l", desc = "(Lpk;)Z")
        fun hitByEntity(method: MethodNode) {
            val attackEvent = InsnList()
            attackEvent.add(VarInsnNode(Opcodes.ALOAD, 0))
            attackEvent.add(VarInsnNode(Opcodes.ALOAD, 1))
            attackEvent.add(
                MethodInsnNode(
                    Opcodes.INVOKESTATIC,
                    AttackDistanceTransformer::class.java.canonicalName.replace('.', '/'),
                    "onHitByEntity",
                    "(Ljava/lang/Object;Ljava/lang/Object;)V",
                    false,
                )
            )
            method.instructions.insert(attackEvent)
        }

        @JvmStatic
        fun onHitByEntity(victim: Any?, attacker: Any?) {
            PlayerAttackEvent(victim, attacker).call()
        }
    }
}
