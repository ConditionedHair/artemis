package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.platform.minecraft189.ui.NativeMenuHooks
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode

internal val nativeMenuHooks = Type.getInternalName(NativeMenuHooks::class.java)

internal fun MethodNode.field(owner: String, name: String): FieldInsnNode =
	instructions.filterIsInstance<FieldInsnNode>().first {
		RuntimeMappings.matchesField(owner, name, it.name)
	}

internal fun InsnList.load(field: FieldInsnNode) {
	add(VarInsnNode(Opcodes.ALOAD, 0))
	add(FieldInsnNode(Opcodes.GETFIELD, field.owner, field.name, field.desc))
}
