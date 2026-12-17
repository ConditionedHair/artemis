package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110EntityCulling
import net.minecraft.world.level.block.entity.BlockEntity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Block-entity culling returns vanilla's own "nothing to draw" (null) before extraction, so no render
 * state is submitted. Item and GUI block-entity models do not pass through this method.
 */
@Hook("net/minecraft/client/renderer/blockentity/BlockEntityRenderDispatcher")
internal object BlockEntityRenderDispatcherInjector : Injector() {
	@Modify(
		"tryExtractRenderState",
		"(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer\$CrumblingOverlay;)Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;",
	)
	fun patchTryExtractRenderState(method: MethodNode) {
		if (hasCallback(method, "cullingBlockEntityCulled")) return
		val vanilla = LabelNode()
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(callback("cullingBlockEntityCulled", "(Ljava/lang/Object;)Z"))
			add(JumpInsnNode(IFEQ, vanilla))
			add(InsnNode(ACONST_NULL))
			add(InsnNode(ARETURN))
			add(vanilla)
			add(FrameNode(F_SAME, 0, null, 0, null))
		})
	}

	/** tryExtractRenderState HEAD; true skips extraction. */
	@JvmStatic
	fun cullingBlockEntityCulled(blockEntity: Any): Boolean =
		Minecraft12110EntityCulling.blockEntityCulled(blockEntity as BlockEntity)
}
