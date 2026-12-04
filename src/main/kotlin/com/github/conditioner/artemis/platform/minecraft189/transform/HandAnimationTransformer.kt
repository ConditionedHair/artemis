package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.mod.impl.legacyanimations.LegacyAnimationsMod
import com.github.conditioner.artemis.reflection.ClassAccess
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Redirects the first four first-person item transforms to the legacy swing policy. */
@Hook("net/minecraft/client/renderer/ItemRenderer")
open class HandAnimationTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "renderItemInFirstPerson", desc = "(F)V")
		fun patchFirstPersonItem(method: MethodNode) {
			var replacedCalls = 0
			val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
			val transformMethod =
				mappings.method("net/minecraft/client/renderer/ItemRenderer", "transformFirstPersonItem", "(FF)V")
			for (instruction in method.instructions.toArray()) {
				if (
					replacedCalls < 4 &&
					instruction is MethodInsnNode &&
					instruction.name == transformMethod &&
					instruction.desc == "(FF)V"
				) {
					val insertionPoint = instruction.previous.previous.previous.previous
					method.instructions.remove(instruction.previous.previous.previous)
					method.instructions.remove(instruction.previous.previous)
					method.instructions.remove(instruction.previous)
					method.instructions.remove(instruction)
					val replacement = InsnList()
					replacement.add(VarInsnNode(ALOAD, 0))
					replacement.add(VarInsnNode(FLOAD, 2))
					replacement.add(VarInsnNode(FLOAD, 4))
					replacement.add(
						MethodInsnNode(
							INVOKESTATIC,
							HandAnimationTransformer::class.java.name.replace('.', '/'),
							"applyFirstPersonTransform",
							"(Ljava/lang/Object;FF)V",
							false,
						)
					)
					method.instructions.insert(insertionPoint, replacement)
					replacedCalls++
				}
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
