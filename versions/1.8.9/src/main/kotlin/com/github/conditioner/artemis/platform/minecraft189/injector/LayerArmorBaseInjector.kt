package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

/** Controls whether armour shares the entity's red damage-tint pass. */
@Hook("net/minecraft/client/renderer/entity/layers/LayerArmorBase")
open class LayerArmorBaseInjector : Injector() {
	companion object {
		@JvmStatic
		@Modify(name = "shouldCombineTextures", desc = "()Z")
		fun patchTextureCombining(method: MethodNode) {
			method.instructions.insert(
				InsnList().apply {
					add(
						MethodInsnNode(
							INVOKESTATIC,
							Type.getInternalName(LayerArmorBaseInjector::class.java),
							"shouldCombineTextures",
							"()Z",
							false,
						)
					)
					add(InsnNode(IRETURN))
				}
			)
		}

		/** True only while the mod and its red-armour option are both enabled. */
		@JvmStatic
		fun shouldCombineTextures(): Boolean =
			LegacyAnimationsMod.instance?.shouldCombineTextures ?: false
	}
}
