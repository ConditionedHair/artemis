package com.github.conditioner.artemis.platform.minecraft12110.injector

import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

internal const val RENDER_WIDGET_DESC = "(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"

internal fun returnIf(condition: InsnList.() -> Unit): InsnList =
	InsnList().apply {
		val vanilla = LabelNode()
		condition()
		add(JumpInsnNode(IFEQ, vanilla))
		add(InsnNode(RETURN))
		add(vanilla)
		add(FrameNode(F_SAME, 0, null, 0, null))
	}

internal fun MethodNode.drawFirst(draw: MethodInsnNode) {
	val head = instructions.firstOrNull { it.opcode >= 0 || it is FrameNode }
	require(head != null && head !is FrameNode) { "$name of a styled widget now starts with a frame or no code" }
	instructions.insert(
		returnIf {
			add(VarInsnNode(ALOAD, 0))
			add(VarInsnNode(ALOAD, 1))
			add(draw)
		},
	)
}

internal fun MethodNode.callsTo(owner: String, name: String, desc: String): List<MethodInsnNode> {
	val mappedName = hookSymbols.method(owner, name, desc)
	val mappedDesc = hookSymbols.descriptor(desc)
	return instructions.toArray().filterIsInstance<MethodInsnNode>().filter { it.name == mappedName && it.desc == mappedDesc }
}
