package com.github.conditioner.artemis.injection

import com.github.conditioner.artemis.mapping.RuntimeMappings
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

fun returnIf(condition: InsnList.() -> Unit): InsnList =
	InsnList().apply {
		val vanilla = LabelNode()
		condition()
		add(JumpInsnNode(IFEQ, vanilla))
		add(InsnNode(RETURN))
		add(vanilla)
		add(FrameNode(F_SAME, 0, null, 0, null))
	}

fun MethodNode.startsWithInstruction(): Boolean {
	val head = instructions.firstOrNull { it.opcode >= 0 || it is FrameNode }
	return head != null && head !is FrameNode
}

fun MethodNode.callsTo(
	symbols: RuntimeMappings,
	owner: String,
	name: String,
	desc: String,
	expected: Int? = null,
	calledOn: String = owner,
): List<MethodInsnNode> {
	val mappedName = symbols.method(owner, name, desc)
	val mappedDesc = symbols.descriptor(desc)
	val mappedOwner = symbols[calledOn]
	val calls = instructions.toArray().filterIsInstance<MethodInsnNode>().filter {
		it.owner == mappedOwner && it.name == mappedName && it.desc == mappedDesc
	}
	require(expected == null || calls.size == expected) { "${this.name} calls $calledOn.$name ${calls.size} times, expected $expected" }
	return calls
}

fun MethodNode.redirect(
	calls: List<MethodInsnNode>,
	replacement: MethodInsnNode,
	extraArguments: InsnList.() -> Unit = {},
) {
	for (call in calls) {
		instructions.insertBefore(call, InsnList().apply(extraArguments))
		instructions.set(call, replacement.clone(emptyMap()))
	}
}
