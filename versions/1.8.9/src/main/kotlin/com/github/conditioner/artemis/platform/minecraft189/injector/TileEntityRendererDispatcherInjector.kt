package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EntityCulling
import net.minecraft.tileentity.TileEntity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Block-entity culling returns before the world draw. Inventory and item rendering call
 * `renderTileEntityAt` directly and are never culled.
 */
@Hook("net/minecraft/client/renderer/tileentity/TileEntityRendererDispatcher")
internal object TileEntityRendererDispatcherInjector : Injector() {
	@Modify(name = "renderTileEntity", desc = "(Lnet/minecraft/tileentity/TileEntity;FI)V")
	fun renderTileEntity(method: MethodNode) {
		if (hasCallback(method, "cullingBlockEntityCulled")) return
		val vanilla = LabelNode()
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(callback("cullingBlockEntityCulled", "(Ljava/lang/Object;)Z"))
			add(JumpInsnNode(IFEQ, vanilla))
			add(InsnNode(RETURN))
			add(vanilla)
			add(FrameNode(F_SAME, 0, null, 0, null))
		})
	}

	/** renderTileEntity HEAD; true skips the draw. */
	@JvmStatic
	fun cullingBlockEntityCulled(blockEntity: Any): Boolean =
		Minecraft189EntityCulling.blockEntityCulled(blockEntity as TileEntity)
}
