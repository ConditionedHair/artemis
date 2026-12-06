package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.platform.minecraft189.ui.NativeScreenBackground
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

/** Replaces only the out-of-world dirt texture, not in-world dimming or screen content. */
@Hook("net/minecraft/client/gui/GuiScreen")
class NativeBackgroundTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "drawBackground", desc = "(I)V")
		fun drawBackground(method: MethodNode) {
			val fields = method.instructions.filterIsInstance<FieldInsnNode>()
			val dimensions = listOf("width", "height").map { name ->
				fields.first {
					RuntimeMappings.matchesField(
						"net/minecraft/client/gui/GuiScreen", name, it.name
					)
				}
			}
			method.apply {
				tryCatchBlocks.clear()
				localVariables?.clear()
				instructions.apply {
					clear()
					dimensions.forEach {
						add(VarInsnNode(ALOAD, 0))
						add(FieldInsnNode(GETFIELD, it.owner, it.name, it.desc))
					}
					add(
						MethodInsnNode(
							INVOKESTATIC,
							Type.getInternalName(NativeScreenBackground::class.java),
							"draw",
							"(II)V",
							false,
						)
					)
					add(InsnNode(RETURN))
				}
			}
		}
	}
}
