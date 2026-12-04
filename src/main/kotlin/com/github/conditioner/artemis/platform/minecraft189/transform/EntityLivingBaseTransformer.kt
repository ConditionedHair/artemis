package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/**
 * Permanent 1.8.9 mouse-delay correction: local targeting uses Entity's camera yaw,
 * not EntityLivingBase's tick-updated head yaw. Preserve partial-tick interpolation
 * and the vanilla head-based look calculation for every other living entity.
 */
@Hook("net/minecraft/entity/EntityLivingBase")
open class EntityLivingBaseTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "getLook", desc = "(F)Lnet/minecraft/util/Vec3;")
		fun patchPlayerLookVector(method: MethodNode) {
			val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
			val clientPlayerClass = mappings["net/minecraft/client/entity/EntityPlayerSP"]
			val entityClass = mappings["net/minecraft/entity/Entity"]
			val immediatePlayerLook = InsnList()
			immediatePlayerLook.add(VarInsnNode(ALOAD, 0))
			immediatePlayerLook.add(TypeInsnNode(INSTANCEOF, clientPlayerClass))
			val vanillaLook = LabelNode()
			immediatePlayerLook.add(JumpInsnNode(IFEQ, vanillaLook))
			immediatePlayerLook.add(VarInsnNode(ALOAD, 0))
			immediatePlayerLook.add(VarInsnNode(FLOAD, 1))
			immediatePlayerLook.add(
				MethodInsnNode(INVOKESPECIAL, entityClass, method.name, method.desc, false)
			)
			immediatePlayerLook.add(InsnNode(ARETURN))
			immediatePlayerLook.add(vanillaLook)
			method.instructions.insert(immediatePlayerLook)
		}
	}
}
