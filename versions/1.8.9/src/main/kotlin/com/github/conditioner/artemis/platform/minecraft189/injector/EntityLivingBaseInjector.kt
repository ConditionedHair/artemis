package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.PlayerJumpEvent
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/entity/EntityLivingBase")
internal object EntityLivingBaseInjector : Injector() {
	@Modify("getLook", "(F)Lnet/minecraft/util/Vec3;")
	fun patchGetLook(method: MethodNode) {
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
	@Inject("jump", "()V", At("RETURN"))
	fun onJump(entity: Any?) {
		PlayerJumpEvent(entity).call()
	}
}
