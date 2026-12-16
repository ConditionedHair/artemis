package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.platform.minecraft189.nametag.Minecraft189Nametags
import net.minecraft.client.renderer.entity.RenderManager
import net.minecraft.entity.Entity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/inventory/GuiInventory")
internal object GuiInventoryInjector : Injector() {
	@Modify(name = "drawEntityOnScreen", desc = "(IIIFFLnet/minecraft/entity/EntityLivingBase;)V")
	fun drawEntityOnScreen(method: MethodNode) {
		if (hasCallback(method, "inventoryEntity")) return
		val mappings = RuntimeMappings.forClass(Type.getArgumentTypes(method.desc).last().internalName)
		val call = method.instructions.filterIsInstance<MethodInsnNode>().single {
			it.owner == mappings["net/minecraft/client/renderer/entity/RenderManager"] && it.desc == mappings.descriptor("(Lnet/minecraft/entity/Entity;DDDFF)Z") && RuntimeMappings.matchesMethod("net/minecraft/client/renderer/entity/RenderManager", "renderEntityWithPosYaw", "(Lnet/minecraft/entity/Entity;DDDFF)Z", it.name)
		}
		method.instructions.set(call, callback("inventoryEntity", "(Ljava/lang/Object;Ljava/lang/Object;DDDFF)Z"))
	}

	/** In place of RenderManager.renderEntityWithPosYaw, bracketing the inventory preview. */
	@JvmStatic
	fun inventoryEntity(manager: Any, entity: Any, x: Double, y: Double, z: Double, yaw: Float, partialTicks: Float): Boolean =
		Minecraft189Nametags.renderInventoryEntity(manager as RenderManager, entity as Entity, x, y, z, yaw, partialTicks)
}
