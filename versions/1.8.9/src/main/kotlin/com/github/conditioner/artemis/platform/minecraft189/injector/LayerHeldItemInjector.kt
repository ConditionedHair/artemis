package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189LegacyAnimations
import net.minecraft.client.renderer.ItemRenderer
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType
import net.minecraft.entity.EntityLivingBase
import net.minecraft.item.ItemStack
import org.objectweb.asm.Opcodes.ALOAD
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode

@Hook("net/minecraft/client/renderer/entity/layers/LayerHeldItem")
internal object LayerHeldItemInjector : Injector() {
	@Modify("doRenderLayer", "(Lnet/minecraft/entity/EntityLivingBase;FFFFFFF)V")
	fun patchDoRenderLayer(method: MethodNode) {
		if (hasCallback(method, "renderThirdPersonItem")) return
		val push =
			method.callsTo(hookSymbols, "net/minecraft/client/renderer/GlStateManager", "pushMatrix", "()V", expected = 1).single()
		val render = method.callsTo(hookSymbols, ITEM_RENDERER, "renderItem", RENDER_ITEM, expected = 1).single()
		method.instructions.insert(push, InsnList().apply {
			add(VarInsnNode(ALOAD, 1))
			add(callback("alignHeldItem", "(Ljava/lang/Object;)V"))
		})
		method.instructions.set(render, callback("renderThirdPersonItem", RENDER_ITEM_CALLBACK))
	}

	@JvmStatic
	fun alignHeldItem(holder: Any) = Minecraft189LegacyAnimations.alignWithSneakingArm(holder as EntityLivingBase)

	@JvmStatic
	fun renderThirdPersonItem(renderer: Any, holder: Any, stack: Any, type: Any) =
		Minecraft189LegacyAnimations.renderThirdPerson(
			renderer as ItemRenderer, holder as EntityLivingBase, stack as ItemStack, type as TransformType,
		)
}
