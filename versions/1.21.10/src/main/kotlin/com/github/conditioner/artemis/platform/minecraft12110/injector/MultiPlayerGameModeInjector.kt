package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.impl.reach.PlayerAttackEvent
import com.github.conditioner.artemis.mod.impl.reach.ReachDistanceHud
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Every local attack passes here on the client, before the packet is sent. */
@Hook("net/minecraft/client/multiplayer/MultiPlayerGameMode")
internal object MultiPlayerGameModeInjector : Injector() {
	@Modify("attack", "(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V")
	fun patchAttack(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 2))
			add(VarInsnNode(ALOAD, 1))
			add(callback("attack", "(Ljava/lang/Object;Ljava/lang/Object;)V"))
		})
	}

	/** attack HEAD, while the crosshair hit result is still the attacked target. */
	@JvmStatic
	fun attack(victim: Any, attacker: Any) {
		// Keep the latest attack available when the registered HUD is toggled back on.
		if (ModRegistry.findMods(ReachDistanceHud::class.java).isNotEmpty()) PlayerAttackEvent(victim, attacker).call()
	}
}
