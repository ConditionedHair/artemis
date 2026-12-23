package com.github.conditioner.artemis.injection

import org.objectweb.asm.Opcodes.INVOKESTATIC
import org.objectweb.asm.Type
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

abstract class Injector {
	private val owner = Type.getInternalName(javaClass)

	fun callback(name: String, desc: String): MethodInsnNode =
		MethodInsnNode(INVOKESTATIC, owner, name, desc, false)

	fun hasCallback(method: MethodNode, name: String): Boolean =
		method.instructions.any { it is MethodInsnNode && it.owner == owner && it.name == name }
}
