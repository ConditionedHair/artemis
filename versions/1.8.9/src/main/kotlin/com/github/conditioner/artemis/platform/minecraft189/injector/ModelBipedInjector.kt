package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.mod.VanillaOverrides
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/model/ModelBiped")
internal object ModelBipedInjector : Injector() {
	private const val BLOCKING_ARM_YAW = (-Math.PI / 6).toFloat()

	@Modify("setRotationAngles", "(FFFFFFLnet/minecraft/entity/Entity;)V")
	fun patchSetRotationAngles(method: MethodNode) {
		if (hasCallback(method, "blockingArmYaw")) return
		val yaw = method.instructions.filterIsInstance<LdcInsnNode>().single { it.cst == BLOCKING_ARM_YAW }
		method.instructions.insert(yaw, callback("blockingArmYaw", "(F)F"))
	}

	@JvmStatic
	fun blockingArmYaw(vanilla: Float): Float = VanillaOverrides.blockingArmYaw(vanilla)
}
