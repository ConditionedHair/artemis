package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.event.impl.PlayerAttackEvent
import com.github.conditioner.artemis.mod.impl.reach.ReachDistanceHud
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode

@Hook("net/minecraft/entity/Entity")
internal object EntityInjector : Injector() {
	@JvmStatic
	@Modify(name = "hitByEntity", desc = "(Lnet/minecraft/entity/Entity;)Z")
	fun hitByEntity(method: MethodNode) {
		method.instructions.insert(
			InsnList().apply {
				add(VarInsnNode(Opcodes.ALOAD, 0))
				add(VarInsnNode(Opcodes.ALOAD, 1))
				add(
					callback("onHitByEntity", "(Ljava/lang/Object;Ljava/lang/Object;)V")
				)
			}
		)
	}

	@JvmStatic
	fun onHitByEntity(victim: Any?, attacker: Any?) {
		if (ModRegistry.findMods(ReachDistanceHud::class.java).isNotEmpty()) {
			PlayerAttackEvent(victim, attacker).call()
		}
	}
}
