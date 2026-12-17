package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EntityCulling
import net.minecraft.entity.Entity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Entity culling only ever narrows vanilla's answer: every return passes through the gate. */
@Hook("net/minecraft/client/renderer/entity/RenderManager")
internal object RenderManagerInjector : Injector() {
	@Modify(
		name = "shouldRender",
		desc = "(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/renderer/culling/ICamera;DDD)Z",
	)
	fun shouldRender(method: MethodNode) {
		if (hasCallback(method, "cullingEntityVisible")) return
		val returns = method.instructions.filter { it.opcode == IRETURN }
		require(returns.isNotEmpty()) { "No return in ${method.name}${method.desc}" }
		for (exit in returns) {
			method.instructions.insertBefore(exit, InsnList().apply {
				add(VarInsnNode(ALOAD, 1))
				add(callback("cullingEntityVisible", "(ZLjava/lang/Object;)Z"))
			})
		}
	}

	/** Before each shouldRender return. */
	@JvmStatic
	fun cullingEntityVisible(vanilla: Boolean, entity: Any): Boolean =
		Minecraft189EntityCulling.entityVisible(vanilla, entity as Entity)
}
