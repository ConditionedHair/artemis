package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EntityCulling
import net.minecraft.entity.Entity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Entity culling collects its candidates once per entity pass, before any entity is drawn. */
@Hook("net/minecraft/client/renderer/RenderGlobal")
internal object RenderGlobalInjector : Injector() {
	@Modify(
		name = "renderEntities",
		desc = "(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/renderer/culling/ICamera;F)V",
	)
	fun renderEntities(method: MethodNode) {
		if (hasCallback(method, "cullingBeforeEntities")) return
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(VarInsnNode(FLOAD, 3))
			add(callback("cullingBeforeEntities", "(Ljava/lang/Object;F)V"))
		})
	}

	/** renderEntities HEAD. */
	@JvmStatic
	fun cullingBeforeEntities(viewer: Any, partialTicks: Float) =
		Minecraft189EntityCulling.beforeEntities(viewer as Entity, partialTicks)
}
