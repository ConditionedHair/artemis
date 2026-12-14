package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.inject.At
import com.github.conditioner.artemis.injection.inject.Inject
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.platform.minecraft189.ui.NativeScreenBackground
import com.github.conditioner.artemis.reflection.ClassAccess
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/gui/GuiScreen")
open class GuiScreenInjector : Injector() {
	companion object {
		@Modify(name = "handleInput")
		@JvmStatic
		fun handleInputHook(method: MethodNode) {
			KeystrokesInputHooks.patch(method)
		}

		@Inject(
			name = "handleInput",
			at = At("INVOKE", target = "net/minecraft/client/gui/GuiScreen;handleMouseInput()V", shift = At.Shift.BEFORE),
		)
		@JvmStatic
		fun onClick() {
			ClassAccess.getAccess("org.lwjgl.input.Mouse")
		}

		@JvmStatic
		@Modify(name = "drawBackground", desc = "(I)V")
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
