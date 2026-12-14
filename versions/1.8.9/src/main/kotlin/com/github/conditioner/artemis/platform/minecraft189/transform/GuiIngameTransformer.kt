package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.perf.FramePhaseHooks
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

/** Marks the overlay phase for the frame-phase recorder. Observational only, no behaviour change. */
@Hook("net/minecraft/client/gui/GuiIngame")
open class GuiIngameTransformer : ClassTransformer() {
	companion object {
		private val owner = Type.getInternalName(FramePhaseHooks::class.java)

		@Patch(name = "renderGameOverlay", desc = "(F)V")
		@JvmStatic
		fun patchOverlay(method: MethodNode) {
			if (isMark(method.instructions.first, "overlayStart")) return
			method.instructions.insert(hook("overlayStart"))
			method.instructions.filter { it.opcode == Opcodes.RETURN }.forEach { exit ->
				if (!isMark(exit.previous, "overlayEnd")) method.instructions.insertBefore(exit, hook("overlayEnd"))
			}
		}

		private fun hook(name: String) =
			MethodInsnNode(Opcodes.INVOKESTATIC, owner, name, "()V", false)

		private fun isMark(instruction: AbstractInsnNode?, name: String) =
			instruction is MethodInsnNode &&
				instruction.opcode == Opcodes.INVOKESTATIC &&
				instruction.owner == owner &&
				instruction.name == name &&
				instruction.desc == "()V"
	}
}
