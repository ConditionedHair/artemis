package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.platform.minecraft12110.nametag.Minecraft12110Nametags
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.world.entity.Entity
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Brackets the preview's render-state extraction, the 1.21.10 counterpart of 1.8.9's inventory draw. */
@Hook("net/minecraft/client/gui/screens/inventory/InventoryScreen")
internal object InventoryScreenInjector : Injector() {
	@Modify(
		"renderEntityInInventory",
		"(Lnet/minecraft/client/gui/GuiGraphics;IIIIFLorg/joml/Vector3f;Lorg/joml/Quaternionf;Lorg/joml/Quaternionf;Lnet/minecraft/world/entity/LivingEntity;)V",
	)
	fun patchRenderEntityInInventory(method: MethodNode) {
		val create = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
			.single { it.opcode == INVOKEVIRTUAL && it.owner == "hnx" && it.name == "b" && it.desc == "(Lcdv;F)Lhuk;" }
		method.instructions.insert(create, TypeInsnNode(CHECKCAST, "huk"))
		method.instructions.set(create, callback("inventoryRenderState", "(Ljava/lang/Object;Ljava/lang/Object;F)Ljava/lang/Object;"))
	}

	/** In place of EntityRenderer.createRenderState. */
	@JvmStatic
	fun inventoryRenderState(renderer: Any, entity: Any, partialTick: Float): Any =
		Minecraft12110Nametags.inventoryRenderState(renderer as EntityRenderer<*, *>, entity as Entity, partialTick)
}
