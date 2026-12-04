package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.platform.minecraft189.ui.NativeScreenBackground
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode

/** Replaces only the out-of-world dirt texture, not in-world dimming or screen content. */
@Hook("net/minecraft/client/gui/GuiScreen")
class NativeBackgroundTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "drawBackground", desc = "(I)V")
		fun drawBackground(method: MethodNode) {
			val fields = method.instructions.toArray().filterIsInstance<FieldInsnNode>()
			val dimensions = listOf("width", "height").map { name ->
				fields.first {
					RuntimeMappings.matchesField("net/minecraft/client/gui/GuiScreen", name, it.name)
				}
			}
			method.instructions.clear()
			method.tryCatchBlocks.clear()
			method.localVariables?.clear()
			for (field in dimensions) {
				method.instructions.add(VarInsnNode(Opcodes.ALOAD, 0))
				method.instructions.add(FieldInsnNode(Opcodes.GETFIELD, field.owner, field.name, field.desc))
			}
			method.instructions.add(MethodInsnNode(Opcodes.INVOKESTATIC, NativeScreenBackground::class.java.name.replace('.', '/'), "draw", "(II)V", false))
			method.instructions.add(InsnNode(Opcodes.RETURN))
		}
	}
}
