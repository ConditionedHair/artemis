package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/world/entity/LivingEntity")
internal object LivingEntityInjector : Injector() {
	@Modify("jumpFromGround", "()V")
	fun patchJumpFromGround(method: MethodNode) {
		method.instructions.insert(InsnList().apply {
			add(VarInsnNode(ALOAD, 0))
			add(callback("jump", "(Ljava/lang/Object;)V"))
		})
	}

	/** jumpFromGround HEAD; KeystrokesInput ignores every entity but the local player. */
	@JvmStatic
	fun jump(entity: Any) = KeystrokesInput.onJump(entity)
}
