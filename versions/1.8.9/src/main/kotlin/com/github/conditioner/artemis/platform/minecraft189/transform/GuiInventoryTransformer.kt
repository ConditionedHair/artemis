package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/inventory/GuiInventory")
class GuiInventoryTransformer : ClassTransformer() {
	@Patch(name = "drawEntityOnScreen", desc = "(IIIFFLnet/minecraft/entity/EntityLivingBase;)V")
	fun drawEntityOnScreen(method: MethodNode) {
		if (method.hasNametagHook("renderInventoryEntity")) return
		val mappings = RuntimeMappings.forClass(Type.getArgumentTypes(method.desc).last().internalName)
		val call = method.instructions.filterIsInstance<MethodInsnNode>().single {
			it.owner == mappings["net/minecraft/client/renderer/entity/RenderManager"] && it.desc == mappings.descriptor("(Lnet/minecraft/entity/Entity;DDDFF)Z") && RuntimeMappings.matchesMethod("net/minecraft/client/renderer/entity/RenderManager", "renderEntityWithPosYaw", "(Lnet/minecraft/entity/Entity;DDDFF)Z", it.name)
		}
		method.instructions.set(call, MethodInsnNode(INVOKESTATIC, nametagHooks, "renderInventoryEntity", mappings.descriptor("(Lnet/minecraft/client/renderer/entity/RenderManager;Lnet/minecraft/entity/Entity;DDDFF)Z"), false))
	}
}
