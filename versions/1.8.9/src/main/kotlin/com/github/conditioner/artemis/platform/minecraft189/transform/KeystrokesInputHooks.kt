package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.mod.impl.keystrokes.KeystrokesInput
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

/** Observe each consumed raw input event once without changing existing UI event delivery. */
internal object KeystrokesInputHooks {
	fun patch(method: MethodNode) {
		method.instructions
			.filterIsInstance<MethodInsnNode>()
			.filter { it.opcode == Opcodes.INVOKESTATIC && it.name == "next" && it.desc == "()Z" }
			.forEach {
				it.name = when (it.owner) {
					"org/lwjgl/input/Mouse" -> "nextMouseEvent"
					"org/lwjgl/input/Keyboard" -> "nextKeyboardEvent"
					else -> return@forEach
				}
				it.owner = Type.getInternalName(KeystrokesInput::class.java)
			}
	}
}
