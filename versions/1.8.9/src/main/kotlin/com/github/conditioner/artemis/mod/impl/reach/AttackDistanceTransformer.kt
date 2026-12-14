package com.github.conditioner.artemis.mod.impl.reach

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode

/** Minecraft 1.8.9 hook, installed by the native platform rather than shared HUD construction. */
@Hook("net/minecraft/entity/Entity")
open class AttackDistanceTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "hitByEntity", desc = "(Lnet/minecraft/entity/Entity;)Z")
		fun hitByEntity(method: MethodNode) {
			method.instructions.insert(
				InsnList().apply {
					add(VarInsnNode(Opcodes.ALOAD, 0))
					add(VarInsnNode(Opcodes.ALOAD, 1))
					add(
						MethodInsnNode(
							Opcodes.INVOKESTATIC,
							Type.getInternalName(AttackDistanceTransformer::class.java),
							"onHitByEntity",
							"(Ljava/lang/Object;Ljava/lang/Object;)V",
							false,
						)
					)
				}
			)
		}

		@JvmStatic
		fun onHitByEntity(victim: Any?, attacker: Any?) {
			PlayerAttackEvent(victim, attacker).call()
		}
	}
}
