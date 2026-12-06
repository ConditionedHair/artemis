package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.reflection.ClassAccess
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

/** Redirects the first four first-person item transforms to the legacy swing policy. */
@Hook("net/minecraft/client/renderer/ItemRenderer")
open class HandAnimationTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "renderItemInFirstPerson", desc = "(F)V")
		fun patchFirstPersonItem(method: MethodNode) {
			val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
			val transformMethod = mappings.method(
				"net/minecraft/client/renderer/ItemRenderer",
				"transformFirstPersonItem",
				"(FF)V",
			)
			val instructions = method.instructions
			instructions
				.filterIsInstance<MethodInsnNode>()
				.filter { it.name == transformMethod && it.desc == "(FF)V" }
				.take(4)
				.forEach { instruction ->
					val insertionPoint = instruction.previous.previous.previous.previous
					repeat(3) {
						instructions.remove(instruction.previous)
					}
					instructions.remove(instruction)
					instructions.insert(
						insertionPoint,
						InsnList().apply {
							add(VarInsnNode(ALOAD, 0))
							add(VarInsnNode(FLOAD, 2))
							add(VarInsnNode(FLOAD, 4))
							add(
								MethodInsnNode(
									INVOKESTATIC,
									Type.getInternalName(HandAnimationTransformer::class.java),
									"applyFirstPersonTransform",
									"(Ljava/lang/Object;FF)V",
									false,
								)
							)
						}
					)
				}
		}

		/**
		 * Calls the vanilla transform, retaining swing progress only for enabled legacy block
		 * hitting.
		 */
		@JvmStatic
		fun applyFirstPersonTransform(renderer: Any?, equipProgress: Float, swingProgress: Float) {
			val settings = LegacyAnimationsMod.instance!!.settings
			val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
			val rendererName = "net/minecraft/client/renderer/ItemRenderer"
			val rendererClass = mappings[rendererName].replace('/', '.')
			val transformMethod = mappings.method(rendererName, "transformFirstPersonItem", "(FF)V")
			val appliedSwing =
				if (settings.getInt("oldBlockHit") == 1 && settings.getBoolean("enabled"))
					swingProgress
				else 0.0F
			ClassAccess.getAccess(rendererClass)!!.getMethod(
				transformMethod,
				Float::class.javaPrimitiveType!!,
				Float::class.javaPrimitiveType!!,
			)!!
				.invoke(renderer, equipProgress, appliedSwing)
		}
	}
}
