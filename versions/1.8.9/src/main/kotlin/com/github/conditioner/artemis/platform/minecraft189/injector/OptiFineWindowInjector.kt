package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

/** On macOS, leave display mode and resize handling to Minecraft. */
@Hook("Config")
internal object OptiFineWindowInjector : Injector() {
	@Modify(name = "checkDisplayMode")
	fun checkDisplayMode(method: MethodNode) {
		method.instructions.clear()
		method.tryCatchBlocks.clear()
		method.localVariables?.clear()
		method.visibleLocalVariableAnnotations?.clear()
		method.invisibleLocalVariableAnnotations?.clear()
		method.instructions.add(InsnNode(Opcodes.RETURN))
	}

	@Modify(name = "checkDisplaySettings")
	fun checkDisplaySettings(method: MethodNode) {
		for (instruction in method.instructions.toArray()) {
			if (instruction is MethodInsnNode && instruction.opcode == Opcodes.INVOKESTATIC &&
				instruction.owner == "org/lwjgl/opengl/Display" &&
				instruction.name == "setResizable" && instruction.desc == "(Z)V") {
				method.instructions.set(instruction, InsnNode(Opcodes.POP))
			}
		}
	}
}
