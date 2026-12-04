package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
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

/** Only omit the vanilla thumb, after the complete native value/callback/caption update. */
open class NativeSliderPaintingTransformer : ClassTransformer() {
	@Patch(name = "b", desc = "(Lave;II)V")
	fun mouseDragged(method: MethodNode) {
		// Both named and inherited-obfuscated registrations can resolve to this method.
		if (method.instructions.toArray().filterIsInstance<MethodInsnNode>().any {
				it.owner == "com/github/conditioner/artemis/platform/minecraft189/ui/NativeControlHooks" && it.name == "isSupported"
			}) return
		val caption = method.instructions.toArray().filterIsInstance<FieldInsnNode>().last {
			it.opcode == Opcodes.PUTFIELD && (it.name == "j" || it.name == "displayString") && it.desc == "Ljava/lang/String;"
		}
		val calls = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
		val texture = calls.firstOrNull {
			(it.owner == "ave" || it.owner == "net/minecraft/client/Minecraft") && (it.desc == "()Lbmj;" || it.desc == "()Lnet/minecraft/client/renderer/texture/TextureManager;")
		}
		val painting = if (texture != null) {
			texture.previous.also { require(it is VarInsnNode && it.opcode == Opcodes.ALOAD && it.`var` == 1) }
		} else {
			val color = calls.first { (it.owner == "bfl" || it.owner == "net/minecraft/client/renderer/GlStateManager") && it.desc == "(FFFF)V" }
			var start = color.previous
			repeat(4) {
				require(start.opcode == Opcodes.FCONST_1)
				if (it < 3) start = start.previous
			}
			start
		}
		// GuiSlider notifies its responder AFTER the caption write. Keep that callback,
		// and insert after the idle-branch label, immediately before the first GL work.
		require(method.instructions.indexOf(caption) < method.instructions.indexOf(painting))
		val native = LabelNode()
		method.instructions.insertBefore(painting, InsnList().apply {
			add(VarInsnNode(Opcodes.ALOAD, 0))
			add(MethodInsnNode(Opcodes.INVOKESTATIC, "com/github/conditioner/artemis/platform/minecraft189/ui/NativeControlHooks", "isSupported", "(L${buttonOwner(method)};)Z", false))
			add(JumpInsnNode(Opcodes.IFEQ, native))
			add(InsnNode(Opcodes.RETURN))
			add(native)
			add(FrameNode(Opcodes.F_SAME, 0, null, 0, null))
		})
	}

	private fun buttonOwner(method: MethodNode): String =
		if (method.desc == "(Lave;II)V") "avs" else "net/minecraft/client/gui/GuiButton"
}

@Hook("awj")
class NativeOptionSliderTransformer : NativeSliderPaintingTransformer()

@Hook("avx")
class NativePageSliderTransformer : NativeSliderPaintingTransformer()

@Hook("axz\$a")
class NativeVolumeSliderTransformer : NativeSliderPaintingTransformer()

// GuiOptionSliderOF inherits awj.mouseDragged unchanged. The shader slider has its own body.
@Hook("net.optifine.shaders.gui.GuiSliderShaderOption")
class OptiFineShaderSliderTransformer : NativeSliderPaintingTransformer() {
	// External OptiFine owners need not have entries in vanilla MCP mappings.
	@Patch(name = "mouseDragged", desc = "(Lnet/minecraft/client/Minecraft;II)V")
	fun namedMouseDragged(method: MethodNode) = mouseDragged(method)
}
