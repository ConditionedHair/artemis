package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.platform.minecraft189.ui.NativeMenuHooks
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.FrameNode
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.JumpInsnNode
import org.objectweb.asm.tree.LabelNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode

private val nativeMenuHooks = NativeMenuHooks::class.java.name.replace('.', '/')

private fun MethodNode.field(obfuscated: String, named: String): FieldInsnNode =
	instructions.toArray().filterIsInstance<FieldInsnNode>().first { it.name == obfuscated || it.name == named }

private fun InsnList.load(field: FieldInsnNode) {
	add(VarInsnNode(Opcodes.ALOAD, 0))
	add(FieldInsnNode(Opcodes.GETFIELD, field.owner, field.name, field.desc))
}

@Hook("aya")
class MainMenuTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "b")
		fun initGui(method: MethodNode) {
			val buttons = method.field("n", "buttonList")
			val width = method.field("l", "width")
			val height = method.field("m", "height")
			// Run after native/demo button creation, but before native warning bounds are measured.
			val lock = method.instructions.toArray().filterIsInstance<FieldInsnNode>().first { it.desc == "Ljava/lang/Object;" }
			require(lock.previous is VarInsnNode && lock.previous.opcode == Opcodes.ALOAD)
			method.instructions.insertBefore(lock.previous, InsnList().apply {
				load(buttons)
				load(width)
				load(height)
				add(MethodInsnNode(Opcodes.INVOKESTATIC, nativeMenuHooks, "layout", "(Ljava/util/List;II)V", false))
			})
		}

		@JvmStatic
		@Patch(name = "a", desc = "(IIF)V")
		fun drawScreen(method: MethodNode) {
			val buttons = method.field("n", "buttonList")
			val width = method.field("l", "width")
			val height = method.field("m", "height")
			// Keep the complete native warning, GuiScreen button/label draw, and Realms overlay tail.
			// Only panorama, Minecraft logo, random splash and footer art are replaced.
			val warning = method.instructions.toArray().filterIsInstance<FieldInsnNode>().first {
				(it.name == "x" || it.name == "openGLWarning1") && it.next.opcode == Opcodes.IFNULL
			}
			val start = warning.previous
			require(start is VarInsnNode && start.opcode == Opcodes.ALOAD)
			require(method.tryCatchBlocks.isEmpty())
			while (method.instructions.first !== start) method.instructions.remove(method.instructions.first)
			// The removed art used temporary locals 4..11. The retained tail uses only arguments.
			for (instruction in method.instructions.toArray()) {
				if (instruction is FrameNode) method.instructions.set(instruction, FrameNode(Opcodes.F_SAME, 0, null, 0, null))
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

@Hook("avs")
class VanillaButtonTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "a", desc = "(I)V")
		fun setWidth(method: MethodNode) {
			val width = method.field("f", "width")
			val height = if (width.name == "f") "g" else "height"
			for (instruction in method.instructions.toArray()) {
				if (instruction.opcode != Opcodes.RETURN) continue
				method.instructions.insertBefore(instruction, InsnList().apply {
					add(VarInsnNode(Opcodes.ALOAD, 0))
					add(VarInsnNode(Opcodes.ALOAD, 0))
					add(FieldInsnNode(Opcodes.GETFIELD, width.owner, height, "I"))
					add(MethodInsnNode(Opcodes.INVOKESTATIC, nativeMenuHooks, "resizeHeight", "(I)I", false))
					add(FieldInsnNode(Opcodes.PUTFIELD, width.owner, height, "I"))
				})
			}
		}

		@JvmStatic
		@Patch(name = "a", desc = "(Lave;II)V")
		fun drawButton(method: MethodNode) {
			val width = method.field("f", "width")
			val height = method.field("g", "height")
			val hover = method.instructions.toArray().filterIsInstance<FieldInsnNode>().first {
				it.opcode == Opcodes.PUTFIELD && (it.name == "n" || it.name == "hovered")
			}
			val controlHooks = "com/github/conditioner/artemis/platform/minecraft189/ui/NativeControlHooks"
			val drag = method.instructions.toArray().filterIsInstance<MethodInsnNode>().single {
				(it.name == "b" || it.name == "mouseDragged") && it.desc == method.desc
			}
			val native = LabelNode()
			// Visibility/hover stay native. Known controls still dispatch mouseDragged exactly
			// once before painting, so value snapping, callbacks and live captions stay native.
			// Slider transformers suppress only their texture tail, not the update prefix.
			method.instructions.insert(hover, InsnList().apply {
				add(VarInsnNode(Opcodes.ALOAD, 0))
				add(MethodInsnNode(Opcodes.INVOKESTATIC, controlHooks, "isSupported", "(L${hover.owner};)Z", false))
				add(JumpInsnNode(Opcodes.IFEQ, native))
				add(VarInsnNode(Opcodes.ALOAD, 0))
				add(VarInsnNode(Opcodes.ALOAD, 1))
				add(VarInsnNode(Opcodes.ILOAD, 2))
				add(VarInsnNode(Opcodes.ILOAD, 3))
				add(MethodInsnNode(drag.opcode, drag.owner, drag.name, drag.desc, drag.itf))
				add(VarInsnNode(Opcodes.ALOAD, 0))
				load(width)
				load(height)
				load(hover)
				add(MethodInsnNode(Opcodes.INVOKESTATIC, controlHooks, "drawButton", "(L${hover.owner};IIZ)Z", false))
				add(InsnNode(Opcodes.POP))
				add(InsnNode(Opcodes.RETURN))
				add(native)
				add(FrameNode(Opcodes.F_SAME, 0, null, 0, null))
			})
		}
	}
}
