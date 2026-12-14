package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.FrameNode
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode

@Hook("net/minecraft/client/gui/GuiMainMenu")
class GuiMainMenuTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "initGui")
		fun initGui(method: MethodNode) {
			val buttons = method.field("net/minecraft/client/gui/GuiScreen", "buttonList")
			val width = method.field("net/minecraft/client/gui/GuiScreen", "width")
			val height = method.field("net/minecraft/client/gui/GuiScreen", "height")
			// Run after native/demo button creation, but before native warning bounds are measured.
			val lock = method.instructions.filterIsInstance<FieldInsnNode>().first { it.desc == "Ljava/lang/Object;" }
			require(lock.previous is VarInsnNode && lock.previous.opcode == Opcodes.ALOAD)
			method.instructions.insertBefore(lock.previous, InsnList().apply {
				load(buttons)
				load(width)
				load(height)
				add(MethodInsnNode(Opcodes.INVOKESTATIC, nativeMenuHooks, "layout", "(Ljava/util/List;II)V", false))
			})
		}

		@JvmStatic
		@Patch(name = "drawScreen", desc = "(IIF)V")
		fun drawScreen(method: MethodNode) {
			val buttons = method.field("net/minecraft/client/gui/GuiScreen", "buttonList")
			val width = method.field("net/minecraft/client/gui/GuiScreen", "width")
			val height = method.field("net/minecraft/client/gui/GuiScreen", "height")
			// Keep the complete native warning, GuiScreen button/label draw, and Realms overlay tail.
			// Only panorama, Minecraft logo, random splash and footer art are replaced.
			val warning = method.field("net/minecraft/client/gui/GuiMainMenu", "openGLWarning1")
			require(warning.next.opcode == Opcodes.IFNULL)
			val start = warning.previous
			require(start is VarInsnNode && start.opcode == Opcodes.ALOAD)
			require(method.tryCatchBlocks.isEmpty())
			method.instructions.takeWhile { it !== start }.forEach(method.instructions::remove)
			// The removed art used temporary locals 4..11. The retained tail uses only arguments.
			method.instructions.filterIsInstance<FrameNode>().forEach {
				method.instructions.set(it, FrameNode(Opcodes.F_SAME, 0, null, 0, null))
			}
			method.localVariables?.clear()
			method.instructions.insert(InsnList().apply {
				load(buttons)
				load(width)
				load(height)
				add(MethodInsnNode(Opcodes.INVOKESTATIC, nativeMenuHooks, "drawMainMenu", "(Ljava/util/List;II)V", false))
			})
		}
	}
}
