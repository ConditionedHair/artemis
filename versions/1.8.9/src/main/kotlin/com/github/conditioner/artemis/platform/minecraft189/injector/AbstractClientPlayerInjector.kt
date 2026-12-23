package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.mod.impl.capes.CapesMod
import net.minecraft.client.entity.AbstractClientPlayer
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/entity/AbstractClientPlayer")
internal object AbstractClientPlayerInjector : Injector() {
	@Modify("getLocationCape", "()Lnet/minecraft/util/ResourceLocation;")
	fun patchGetLocationCape(method: MethodNode) {
		if (hasCallback(method, "capeTexture")) return
		val returns = method.instructions.toArray().filter { it.opcode == ARETURN }
		check(returns.isNotEmpty()) { "getLocationCape has no return" }
		for (exit in returns) {
			method.instructions.insertBefore(exit, InsnList().apply {
				add(VarInsnNode(ALOAD, 0))
				add(callback("capeTexture", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
				add(TypeInsnNode(CHECKCAST, hookSymbols["net/minecraft/util/ResourceLocation"]))
			})
		}
	}

	@JvmStatic
	fun capeTexture(vanilla: Any?, player: Any): Any? =
		CapesMod.cape((player as AbstractClientPlayer).gameProfile.name)?.texture ?: vanilla
}
