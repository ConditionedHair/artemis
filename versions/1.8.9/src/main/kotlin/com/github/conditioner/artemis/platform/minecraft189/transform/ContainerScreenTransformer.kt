package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189EnderChestTracker
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode

@Hook("net/minecraft/client/gui/inventory/GuiContainer")
class ContainerScreenTransformer : ClassTransformer() {
	companion object {
		@Patch(name = "onGuiClosed")
		@JvmStatic
		fun transformOnGuiClosed(method: MethodNode) {
			method.instructions.insert(
				InsnList().apply {
					add(VarInsnNode(Opcodes.ALOAD, 0))
					add(
						MethodInsnNode(
							Opcodes.INVOKESTATIC,
							Type.getInternalName(ContainerScreenTransformer::class.java),
							"onClose",
							"(Ljava/lang/Object;)V",
							false,
						)
					)
				}
			)
		}

		@JvmStatic
		fun onClose(screen: Any) {
			Minecraft189EnderChestTracker.onClose(screen)
		}
	}
}
