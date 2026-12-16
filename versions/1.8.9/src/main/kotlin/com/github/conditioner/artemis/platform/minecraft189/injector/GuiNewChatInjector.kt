package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.mod.impl.chat.ChatOptimizationsMod
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

/** Injects the chat background and text-shadow switches without changing chat layout. */
@Hook("net/minecraft/client/gui/GuiNewChat")
internal object GuiNewChatInjector : Injector() {
	@JvmStatic
	@Modify(name = "drawChat", desc = "(I)V")
	fun patchChatRendering(method: MethodNode) {
		var patchedBackground = false
		val mappings = hookSymbols
		val fontRenderer = "net/minecraft/client/gui/FontRenderer"
		val drawStringMethod =
			mappings.method(fontRenderer, "drawStringWithShadow", "(Ljava/lang/String;FFI)I")
		val drawStringWithShadowFlagMethod =
			mappings.method(fontRenderer, "drawString", "(Ljava/lang/String;FFIZ)I")
		val shadowFlagDescriptor = mappings.descriptor("(Ljava/lang/String;FFIZ)I")
		method.instructions.forEach {
			if (
				it is IntInsnNode &&
				it.opcode == BIPUSH &&
				it.operand == 24 &&
				!patchedBackground
			) {
				method.instructions.insert(
					it,
					InsnList().apply {
						add(
							callback("getChatBackgroundScalar", "()I")
						)
						add(InsnNode(IMUL))
					}
				)
				patchedBackground = true
			}
			if (
				it is MethodInsnNode &&
				it.name == drawStringMethod &&
				it.desc == "(Ljava/lang/String;FFI)I"
			) {
				it.name = drawStringWithShadowFlagMethod
				it.desc = shadowFlagDescriptor
				method.instructions.insertBefore(
					it,
					callback("shouldDrawTextShadow", "()Z"),
				)
			}
		}
	}

	/** Zero suppresses the background alpha; one leaves vanilla alpha intact. */
	@get:JvmStatic
	val chatBackgroundScalar: Int
		get() = ChatOptimizationsMod.instance?.chatBackgroundScalar ?: 1

	@JvmStatic
	fun shouldDrawTextShadow(): Boolean =
		ChatOptimizationsMod.instance?.shouldDrawTextShadow ?: true
}
