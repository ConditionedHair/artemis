package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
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

@Hook("net/minecraft/client/gui/GuiButton")
class GuiButtonTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "setWidth", desc = "(I)V")
		fun setWidth(method: MethodNode) {
			val width = method.field("net/minecraft/client/gui/GuiButton", "width")
			val height = RuntimeMappings.forField("net/minecraft/client/gui/GuiButton", "width", width.name).field("net/minecraft/client/gui/GuiButton", "height")
			method.instructions.filter { it.opcode == Opcodes.RETURN }.forEach {
				method.instructions.insertBefore(it, InsnList().apply {
					add(VarInsnNode(Opcodes.ALOAD, 0))
					add(VarInsnNode(Opcodes.ALOAD, 0))
					add(FieldInsnNode(Opcodes.GETFIELD, width.owner, height, "I"))
					add(MethodInsnNode(Opcodes.INVOKESTATIC, nativeMenuHooks, "resizeHeight", "(I)I", false))
					add(FieldInsnNode(Opcodes.PUTFIELD, width.owner, height, "I"))
				})
			}
		}

		@JvmStatic
		@Patch(name = "drawButton", desc = "(Lnet/minecraft/client/Minecraft;II)V")
		fun drawButton(method: MethodNode) {
			val width = method.field("net/minecraft/client/gui/GuiButton", "width")
			val height = method.field("net/minecraft/client/gui/GuiButton", "height")
			val hover = method.instructions.filterIsInstance<FieldInsnNode>().first {
				it.opcode == Opcodes.PUTFIELD && RuntimeMappings.matchesField("net/minecraft/client/gui/GuiButton", "hovered", it.name)
			}
			val controlHooks = "com/github/conditioner/artemis/platform/minecraft189/ui/NativeControlHooks"
			val drag = method.instructions.filterIsInstance<MethodInsnNode>().single {
				RuntimeMappings.matchesMethod("net/minecraft/client/gui/GuiButton", "mouseDragged", "(Lnet/minecraft/client/Minecraft;II)V", it.name) && it.desc == method.desc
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
