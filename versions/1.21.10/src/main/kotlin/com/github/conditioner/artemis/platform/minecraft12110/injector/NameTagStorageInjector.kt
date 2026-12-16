package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer
import net.minecraft.client.renderer.state.CameraRenderState
import net.minecraft.network.chat.Component
import net.minecraft.world.phys.Vec3
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * The single funnel for name and scoreboard labels. Artemis replaces the attachment argument with null
 * for labels it paints itself, so vanilla's own null-attachment return skips them without a new branch.
 */
@Hook("net/minecraft/client/renderer/feature/NameTagFeatureRenderer\$Storage")
internal object NameTagStorageInjector : Injector() {
	@Modify(
		"add",
		"(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/phys/Vec3;ILnet/minecraft/network/chat/Component;ZIDLnet/minecraft/client/renderer/state/CameraRenderState;)V",
	)
	fun patchAdd(method: MethodNode) {
		val first = generateSequence(method.instructions.first) { it.next }.first { it.opcode >= 0 } as VarInsnNode
		check(first.opcode == ALOAD && first.`var` == 2) { "Expected Storage.add to begin with its attachment null check" }
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ALOAD, 1))
			add(VarInsnNode(ALOAD, 2))
			add(VarInsnNode(ILOAD, 3))
			add(VarInsnNode(ALOAD, 4))
			add(VarInsnNode(ILOAD, 5))
			add(VarInsnNode(ILOAD, 6))
			add(VarInsnNode(DLOAD, 7))
			add(VarInsnNode(ALOAD, 9))
			add(callback("nametagSubmit", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;ILjava/lang/Object;ZIDLjava/lang/Object;)Ljava/lang/Object;"))
			add(TypeInsnNode(CHECKCAST, "foh"))
			add(VarInsnNode(ASTORE, 2))
		})
	}

	@Modify("clear", "()V")
	fun patchClear(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(callback("nametagsCleared", "(Ljava/lang/Object;)V"))
		})
	}

	/** add HEAD; the result replaces the attachment argument. */
	@JvmStatic
	fun nametagSubmit(
		storage: Any,
		poseStack: Any,
		attachment: Any?,
		yOffset: Int,
		text: Any,
		seeThrough: Boolean,
		light: Int,
		distance: Double,
		camera: Any,
	): Any? = Minecraft12110Nametags.submit(
		storage as NameTagFeatureRenderer.Storage, poseStack as PoseStack, attachment as Vec3?, yOffset,
		text as Component, seeThrough, light, distance, camera as CameraRenderState,
	)

	/** clear HEAD. */
	@JvmStatic
	fun nametagsCleared(storage: Any) = Minecraft12110Nametags.clear(storage as NameTagFeatureRenderer.Storage)
}
