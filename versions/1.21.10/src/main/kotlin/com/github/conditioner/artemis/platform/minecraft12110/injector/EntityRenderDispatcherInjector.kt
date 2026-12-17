package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110EntityCulling
import net.minecraft.world.entity.Entity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Entity culling only ever narrows vanilla's answer: every return passes through the gate. A culled
 * entity is never extracted, so it leaves no render state or nametag behind.
 */
@Hook("net/minecraft/client/renderer/entity/EntityRenderDispatcher")
internal object EntityRenderDispatcherInjector : Injector() {
	@Modify(
		"shouldRender",
		"(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z",
	)
	fun patchShouldRender(method: MethodNode) {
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
		Minecraft12110EntityCulling.entityVisible(vanilla, entity as Entity)
}
