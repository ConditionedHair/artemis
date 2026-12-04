package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.reflection.ClassAccess
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/gui/GuiScreen")
open class ScreenInputTransformer : ClassTransformer() {
	companion object {
		@Patch(name = "handleInput")
		@JvmStatic
		fun handleInputHook(method: MethodNode) {
			KeystrokesInputHooks.patch(method)
			val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
			val mouseInput = mappings.method("net/minecraft/client/gui/GuiScreen", "handleMouseInput", "()V")
			for (instruction in method.instructions.toArray()) {
				if (instruction is MethodInsnNode && instruction.name == mouseInput && instruction.desc == "()V") {
					method.instructions.insertBefore(
						instruction,
						MethodInsnNode(
							Opcodes.INVOKESTATIC,
							ScreenInputTransformer::class.java.name.replace('.', '/'),
							"onClick",
							"()V",
							false,
						),
					)
				}
			}
		}

		@JvmStatic
		fun onClick() {
			ClassAccess.getAccess("org.lwjgl.input.Mouse")
		}
	}
}
