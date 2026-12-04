package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.mod.impl.chat.ChatOptimizationsMod
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

/** Injects the chat background and text-shadow switches without changing chat layout. */
@Hook("net/minecraft/client/gui/GuiNewChat")
open class ChatRendererTransformer : ClassTransformer() {
	companion object {
		@JvmStatic
		@Patch(name = "drawChat", desc = "(I)V")
		fun patchChatRendering(method: MethodNode) {
			var patchedBackground = false
			val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
			val fontRenderer = "net/minecraft/client/gui/FontRenderer"
			val drawStringMethod =
				mappings.method(fontRenderer, "drawStringWithShadow", "(Ljava/lang/String;FFI)I")
			val drawStringWithShadowFlagMethod =
				mappings.method(fontRenderer, "drawString", "(Ljava/lang/String;FFIZ)I")
			val shadowFlagDescriptor = mappings.descriptor("(Ljava/lang/String;FFIZ)I")
			for (instruction in method.instructions.toArray()) {
				if (
					instruction is IntInsnNode &&
					instruction.opcode == BIPUSH &&
					instruction.operand == 24 &&
					!patchedBackground
				) {
					val backgroundMultiplier = InsnList()
					backgroundMultiplier.add(
						MethodInsnNode(
							INVOKESTATIC,
							ChatRendererTransformer::class.java.name.replace('.', '/'),
							"getChatBackgroundScalar",
							"()I",
							false,
						)
					)
					backgroundMultiplier.add(InsnNode(IMUL))
					method.instructions.insert(instruction, backgroundMultiplier)
					patchedBackground = true
				}
				if (
					instruction is MethodInsnNode &&
					instruction.name == drawStringMethod &&
					instruction.desc == "(Ljava/lang/String;FFI)I"
				) {
					instruction.name = drawStringWithShadowFlagMethod
					instruction.desc = shadowFlagDescriptor
					method.instructions.insertBefore(
						instruction,
						MethodInsnNode(
							INVOKESTATIC,
							ChatRendererTransformer::class.java.name.replace('.', '/'),
							"shouldDrawTextShadow",
							"()Z",
							false,
						),
					)
				}
			}
		}

		/** Zero suppresses the background alpha; one leaves vanilla alpha intact. */
		@get:JvmStatic
		val chatBackgroundScalar: Int
			get() =
				if (
					ChatOptimizationsMod.instance!!.settings.getInt("chatBackground") == 0 &&
					ChatOptimizationsMod.instance!!.settings.getBoolean("enabled")
				)
					0
				else 1

		@JvmStatic
		fun shouldDrawTextShadow(): Boolean =
			ChatOptimizationsMod.instance!!.settings.getInt("textShadow") != 0 ||
				!ChatOptimizationsMod.instance!!.settings.getBoolean("enabled")
	}
}
