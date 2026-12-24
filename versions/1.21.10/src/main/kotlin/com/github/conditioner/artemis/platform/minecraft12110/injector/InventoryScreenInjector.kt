package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.world.entity.Entity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/screens/inventory/InventoryScreen")
internal object InventoryScreenInjector : Injector() {
	private const val ENTITY_RENDERER = "net/minecraft/client/renderer/entity/EntityRenderer"
	private const val RENDER_STATE = "net/minecraft/client/renderer/entity/state/EntityRenderState"

	@Modify("renderEntityInInventory", "(Lnet/minecraft/client/gui/GuiGraphics;IIIIFLorg/joml/Vector3f;Lorg/joml/Quaternionf;Lorg/joml/Quaternionf;Lnet/minecraft/world/entity/LivingEntity;)V")
	fun patchRenderEntityInInventory(method: MethodNode) {
		val create = method.callsTo(
			hookSymbols, ENTITY_RENDERER, "createRenderState", "(Lnet/minecraft/world/entity/Entity;F)L$RENDER_STATE;", expected = 1,
		).single()
		method.instructions.insert(create, TypeInsnNode(CHECKCAST, hookSymbols[RENDER_STATE]))
		method.instructions.set(create, callback("inventoryRenderState", "(Ljava/lang/Object;Ljava/lang/Object;F)Ljava/lang/Object;"))
	}

	@JvmStatic
	fun inventoryRenderState(renderer: Any, entity: Any, partialTick: Float): Any =
		Minecraft12110Nametags.inventoryRenderState(renderer as EntityRenderer<*, *>, entity as Entity, partialTick)
}
