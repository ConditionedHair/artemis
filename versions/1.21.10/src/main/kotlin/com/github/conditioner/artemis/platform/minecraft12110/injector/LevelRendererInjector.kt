package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110EntityCulling
import net.minecraft.client.Camera
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Entity culling's per-frame window: a snapshot opens before vanilla extracts entities and is
 * submitted once block entities are extracted, so it holds every candidate vanilla visited.
 */
@Hook("net/minecraft/client/renderer/LevelRenderer")
internal object LevelRendererInjector : Injector() {
	@Modify(
		"extractVisibleEntities",
		"(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/culling/Frustum;Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/renderer/state/LevelRenderState;)V",
	)
	fun patchExtractVisibleEntities(method: MethodNode) {
		if (hasCallback(method, "cullingBeginFrame")) return
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(callback("cullingBeginFrame", "(Ljava/lang/Object;)V"))
		})
	}

	@Modify(
		"extractVisibleBlockEntities",
		"(Lnet/minecraft/client/Camera;FLnet/minecraft/client/renderer/state/LevelRenderState;)V",
	)
	fun patchExtractVisibleBlockEntities(method: MethodNode) {
		if (hasCallback(method, "cullingEndFrame")) return
		val returns = method.instructions.filter { it.opcode == RETURN }
		require(returns.isNotEmpty()) { "No return in ${method.name}${method.desc}" }
		for (exit in returns) method.instructions.insertBefore(exit, callback("cullingEndFrame", "()V"))
	}

	/** extractVisibleEntities HEAD. */
	@JvmStatic
	fun cullingBeginFrame(camera: Any) = Minecraft12110EntityCulling.beginFrame(camera as Camera)

	/** extractVisibleBlockEntities RETURN. */
	@JvmStatic
	fun cullingEndFrame() = Minecraft12110EntityCulling.endFrame()
}
