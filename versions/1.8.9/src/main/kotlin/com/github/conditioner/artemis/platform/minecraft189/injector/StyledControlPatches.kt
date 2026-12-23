package com.github.conditioner.artemis.platform.minecraft189.injector

import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

internal const val DRAW_BUTTON_DESC = "(Lnet/minecraft/client/Minecraft;II)V"
internal const val GUI = "net/minecraft/client/gui/Gui"
internal const val SPRITE_DESC = "(IIFFIIFF)V"

internal fun returnIf(condition: InsnList.() -> Unit): InsnList =
	InsnList().apply {
		val vanilla = LabelNode()
		condition()
		add(JumpInsnNode(IFEQ, vanilla))
		add(InsnNode(RETURN))
		add(vanilla)
		add(FrameNode(F_SAME, 0, null, 0, null))
	}

internal fun MethodNode.requireInstructionFirst(description: String) {
	val head = instructions.firstOrNull { it.opcode >= 0 || it is FrameNode }
	require(head != null && head !is FrameNode) { "$description now starts with a frame or no code" }
}

internal fun MethodNode.drawIconFirst(drawIcon: MethodInsnNode) {
	requireInstructionFirst("$name of an icon button")
	instructions.insert(
		returnIf {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ILOAD, 2))
			add(VarInsnNode(ILOAD, 3))
			add(drawIcon)
		},
	)
}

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

internal fun MethodNode.callsTo(owner: String, name: String, desc: String, expected: Int): List<MethodInsnNode> {
	val mappedName = hookSymbols.method(owner, name, desc)
	val mappedDesc = hookSymbols.descriptor(desc)
	val calls = instructions.filterIsInstance<MethodInsnNode>().filter { it.name == mappedName && it.desc == mappedDesc }
	require(calls.size == expected) { "${this.name} calls $owner.$name ${calls.size} times, expected $expected" }
	return calls
}

internal fun MethodNode.redirect(
	calls: List<MethodInsnNode>,
	replacement: MethodInsnNode,
	extraArguments: InsnList.() -> Unit = {},
) {
	for (call in calls) {
		instructions.insertBefore(call, InsnList().apply(extraArguments))
		instructions.set(call, replacement.clone(emptyMap()))
	}
}
