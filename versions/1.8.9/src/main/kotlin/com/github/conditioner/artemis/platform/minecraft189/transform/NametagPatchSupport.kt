package com.github.conditioner.artemis.platform.minecraft189.transform

import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

internal const val nametagHooks = "com/github/conditioner/artemis/platform/minecraft189/nametag/NativeNametagHooks"

internal fun MethodNode.hasNametagHook(name: String) = instructions.filterIsInstance<MethodInsnNode>().any { it.owner == nametagHooks && it.name == name }
