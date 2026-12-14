package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.platform.minecraft189.ui.NativeScreenBackground
import com.github.conditioner.artemis.reflection.ClassAccess
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiScreen")
open class GuiScreenTransformer : ClassTransformer() {
	companion object {
		@Patch(name = "handleInput")
		@JvmStatic
		fun handleInputHook(method: MethodNode) {
			KeystrokesInputHooks.patch(method)
			val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
			val mouseInput = mappings.method("net/minecraft/client/gui/GuiScreen", "handleMouseInput", "()V")
			method.instructions
				.filterIsInstance<MethodInsnNode>()
				.filter { it.name == mouseInput && it.desc == "()V" }
				.forEach {
					method.instructions.insertBefore(
						it,
						MethodInsnNode(
							Opcodes.INVOKESTATIC,
							Type.getInternalName(GuiScreenTransformer::class.java),
							"onClick",
							"()V",
							false,
						),
					)
				}
		}

		@JvmStatic
		fun onClick() {
			ClassAccess.getAccess("org.lwjgl.input.Mouse")
		}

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
