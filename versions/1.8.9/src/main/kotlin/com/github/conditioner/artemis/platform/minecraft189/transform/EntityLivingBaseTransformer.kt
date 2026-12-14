package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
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
			method.instructions.insert(
				InsnList().apply {
					val vanillaLook = LabelNode()
					add(VarInsnNode(ALOAD, 0))
					add(TypeInsnNode(INSTANCEOF, clientPlayerClass))
					add(JumpInsnNode(IFEQ, vanillaLook))
					add(VarInsnNode(ALOAD, 0))
					add(VarInsnNode(FLOAD, 1))
					add(MethodInsnNode(INVOKESPECIAL, entityClass, method.name, method.desc, false))
					add(InsnNode(ARETURN))
					add(vanillaLook)
				}
			)
		}

		@JvmStatic
		@Patch(name = "jump", desc = "()V")
		fun patchJump(method: MethodNode) {
			method.instructions.filter { it.opcode == Opcodes.RETURN }.forEach {
				method.instructions.insertBefore(
					it,
					InsnList().apply {
						add(VarInsnNode(Opcodes.ALOAD, 0))
						add(
							MethodInsnNode(
								Opcodes.INVOKESTATIC,
								Type.getInternalName(EntityLivingBaseTransformer::class.java),
								"onJump",
								"(Ljava/lang/Object;)V",
								false,
							)
						)
					}
				)
			}
		}

		@JvmStatic
		fun onJump(entity: Any?) {
			KeystrokesInput.onJump(entity)
		}
	}
}
