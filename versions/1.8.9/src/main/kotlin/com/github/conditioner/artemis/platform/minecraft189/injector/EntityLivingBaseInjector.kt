package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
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
open class EntityLivingBaseInjector : Injector() {
	companion object {
		@JvmStatic
		@Modify(name = "getLook", desc = "(F)Lnet/minecraft/util/Vec3;")
		fun patchPlayerLookVector(method: MethodNode) {
			val mappings = minecraft189HookSymbols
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
					add(FrameNode(F_SAME, 0, null, 0, null))
				}
			)
		}

		@JvmStatic
		@Modify(name = "jump", desc = "()V")
		fun patchJump(method: MethodNode) {
			method.instructions.filter { it.opcode == Opcodes.RETURN }.forEach {
				method.instructions.insertBefore(
					it,
					InsnList().apply {
						add(VarInsnNode(Opcodes.ALOAD, 0))
						add(
							MethodInsnNode(
								Opcodes.INVOKESTATIC,
								Type.getInternalName(EntityLivingBaseInjector::class.java),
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
