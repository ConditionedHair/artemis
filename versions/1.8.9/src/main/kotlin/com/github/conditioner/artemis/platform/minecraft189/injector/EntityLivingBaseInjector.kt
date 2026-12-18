package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

@Hook("net/minecraft/entity/EntityLivingBase")
internal object EntityLivingBaseInjector : Injector() {
	@JvmStatic
	@Modify(name = "getLook", desc = "(F)Lnet/minecraft/util/Vec3;")
	fun patchPlayerLookVector(method: MethodNode) {
		val mappings = hookSymbols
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
						callback("onJump", "(Ljava/lang/Object;)V")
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
