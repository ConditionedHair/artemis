package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.returnIf
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

internal const val DRAW_BUTTON_DESC = "(Lnet/minecraft/client/Minecraft;II)V"
internal const val GUI = "net/minecraft/client/gui/Gui"
internal const val SPRITE_DESC = "(IIFFIIFF)V"

internal fun MethodNode.skipSliderKnob(owner: String, draggingField: String, styled: MethodInsnNode) {
	val dragging = hookSymbols.field(owner, draggingField)
	val check =
		instructions.filterIsInstance<FieldInsnNode>().firstOrNull {
			it.opcode == GETFIELD && it.owner == hookSymbols[owner] && it.name == dragging
		}
	val jump = check?.next as? JumpInsnNode
	require(jump?.opcode == IFEQ) { "$owner.mouseDragged no longer checks $draggingField first" }
	val target = checkNotNull(jump).label
	val frame = generateSequence(target.next) { it.next }.first { it.opcode >= 0 || it is FrameNode }
	require(frame is FrameNode) { "$owner.mouseDragged has no frame where its knob starts" }
	val rect = hookSymbols.method("net/minecraft/client/gui/Gui", "drawTexturedModalRect", "(IIIIII)V")
	val knobs = instructions.filterIsInstance<MethodInsnNode>().filter { it.name == rect && it.desc == "(IIIIII)V" }
	require(knobs.size == 2 && knobs.all { instructions.indexOf(it) > instructions.indexOf(frame) }) {
		"$owner.mouseDragged no longer ends with the two halves of its knob"
	}
	instructions.insert(frame, returnIf { add(styled) })
}
