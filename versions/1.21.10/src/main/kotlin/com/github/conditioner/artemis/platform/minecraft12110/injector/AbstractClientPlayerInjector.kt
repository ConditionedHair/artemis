package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Capes
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.world.entity.player.PlayerSkin
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/player/AbstractClientPlayer")
internal object AbstractClientPlayerInjector : Injector() {
	@Modify("getSkin", "()Lnet/minecraft/world/entity/player/PlayerSkin;")
	fun patchGetSkin(method: MethodNode) {
		if (hasCallback(method, "skinWithCape")) return
		keepReceiverLive(method)
		val exit = method.instructions.toArray().single { it.opcode == ARETURN }
		method.instructions.insertBefore(exit, InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(callback("skinWithCape", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
			add(TypeInsnNode(CHECKCAST, hookSymbols["net/minecraft/world/entity/player/PlayerSkin"]))
		})
	}

	private fun keepReceiverLive(method: MethodNode) {
		val instructions = method.instructions.toArray()
		check(instructions.none { it.opcode == ASTORE && (it as VarInsnNode).`var` == 0 }) { "getSkin overwrites its receiver" }
		val receiver = hookSymbols["net/minecraft/client/player/AbstractClientPlayer"]
		for (frame in instructions.filterIsInstance<FrameNode>()) {
			check(frame.type == F_FULL) { "Expected getSkin to declare full frames" }
			frame.local = listOf<Any>(receiver) + frame.local.orEmpty().drop(1)
		}
	}

	@JvmStatic
	fun skinWithCape(vanilla: Any, player: Any): Any =
		Minecraft12110Capes.apply(vanilla as PlayerSkin, player as AbstractClientPlayer)
}
