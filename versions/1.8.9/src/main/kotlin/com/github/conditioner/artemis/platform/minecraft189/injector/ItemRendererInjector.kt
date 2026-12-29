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
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

internal const val ITEM_RENDERER = "net/minecraft/client/renderer/ItemRenderer"
internal const val RENDER_ITEM =
	"(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;" +
		"Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms\$TransformType;)V"
internal const val RENDER_ITEM_CALLBACK =
	"(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"

@Hook(ITEM_RENDERER)
internal object ItemRendererInjector : Injector() {
	private const val USE_ACTIONS = 4

	@Modify("renderItemInFirstPerson", "(F)V")
	fun patchRenderItemInFirstPerson(method: MethodNode) {
		if (hasCallback(method, "renderFirstPersonItem")) return
		val transforms = method.callsTo(hookSymbols, ITEM_RENDERER, "transformFirstPersonItem", "(FF)V", expected = USE_ACTIONS + 1)
		val render = method.callsTo(hookSymbols, ITEM_RENDERER, "renderItem", RENDER_ITEM, expected = 1).single()
		transforms.take(USE_ACTIONS).forEach { transform ->
			val noSwing = transform.previous
			require(noSwing.opcode == FCONST_0) { "ItemRenderer no longer uses items without a swing" }
			method.instructions.insertBefore(transform, InsnList().apply {
				add(heldStack())
				add(VarInsnNode(FLOAD, 4))
			})
			method.instructions.remove(noSwing)
			method.instructions.set(transform, callback("applyFirstPersonTransform", "(Ljava/lang/Object;FLjava/lang/Object;F)V"))
		}
		method.instructions.set(render, callback("renderFirstPersonItem", RENDER_ITEM_CALLBACK))
	}

	@Modify("doBowTransformations", "(FLnet/minecraft/client/entity/AbstractClientPlayer;)V")
	fun patchDoBowTransformations(method: MethodNode) {
		if (hasCallback(method, "stretchBow")) return
		val scale =
			method.callsTo(hookSymbols, "net/minecraft/client/renderer/GlStateManager", "scale", "(FFF)V", expected = 1).single()
		method.instructions.insertBefore(scale, heldStack())
		method.instructions.set(scale, callback("stretchBow", "(FFFLjava/lang/Object;)V"))
	}

	private fun heldStack() = InsnList().apply {
		add(VarInsnNode(ALOAD, 0))
		add(
			FieldInsnNode(
				GETFIELD,
				hookSymbols[ITEM_RENDERER],
				hookSymbols.field(ITEM_RENDERER, "itemToRender"),
				hookSymbols.descriptor("Lnet/minecraft/item/ItemStack;"),
			)
		)
	}

	@JvmStatic
	fun applyFirstPersonTransform(renderer: Any, equipProgress: Float, stack: Any, swingProgress: Float) =
		Minecraft189LegacyAnimations.transformFirstPerson(
			renderer as ItemRenderer, stack as ItemStack, equipProgress, swingProgress,
		)

	@JvmStatic
	fun renderFirstPersonItem(renderer: Any, holder: Any, stack: Any, type: Any) =
		Minecraft189LegacyAnimations.renderFirstPerson(
			renderer as ItemRenderer, holder as EntityLivingBase, stack as ItemStack, type as TransformType,
		)

	@JvmStatic
	fun stretchBow(x: Float, y: Float, stretch: Float, stack: Any) =
		Minecraft189LegacyAnimations.stretchBow(stack as ItemStack, x, y, stretch)
}
