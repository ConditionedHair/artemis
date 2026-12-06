package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

/** Controls whether armour shares the entity's red damage-tint pass. */
@Hook("net/minecraft/client/renderer/entity/layers/LayerArmorBase")
open class ArmorAnimationTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "shouldCombineTextures", desc = "()Z")
		fun patchTextureCombining(method: MethodNode) {
			method.instructions.insert(
				InsnList().apply {
					add(
						MethodInsnNode(
							INVOKESTATIC,
							Type.getInternalName(ArmorAnimationTransformer::class.java),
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
			LegacyAnimationsMod.instance!!.settings.getInt("redArmor") == 1 &&
				LegacyAnimationsMod.instance!!.settings.getBoolean("enabled")
	}
}
