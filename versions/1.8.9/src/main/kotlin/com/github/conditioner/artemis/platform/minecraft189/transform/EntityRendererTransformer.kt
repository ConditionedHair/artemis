package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.game.RenderGuiEvent
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.mapping.RuntimeMappings
import com.github.conditioner.artemis.mod.impl.fieldofview.FieldOfViewMod
import com.github.conditioner.artemis.perf.FramePhaseHooks
import com.github.conditioner.artemis.platform.GameVersion
import net.minecraft.client.Minecraft
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/EntityRenderer")
open class EntityRendererTransformer : ClassTransformer() {
	companion object {
		@Patch(name = "updateCameraAndRender", desc = "(FJ)V")
		@JvmStatic
		fun transformUpdateCameraAndRender(method: MethodNode) {
			method.instructions.filter { it.opcode == Opcodes.RETURN }.forEach {
				method.instructions.insertBefore(
					it,
					MethodInsnNode(
						Opcodes.INVOKESTATIC,
						Type.getInternalName(EntityRendererTransformer::class.java),
						"callRenderGuiEvent",
						"()V",
						false,
					),
				)
			}
		}

		@JvmStatic
		fun callRenderGuiEvent() {
			RenderGuiEvent().call()
			// Sampled after client GUI listeners so their cost lands in the client phase.
			FramePhaseHooks.frameEnd()
		}

		@JvmStatic
		@Patch(name = "getFOVModifier", desc = "(FZ)F")
		fun patchFovCalculation(method: MethodNode) {
			val instructions = method.instructions.toArray()
			val fovLoad = instructions.indexOfFirst {
				it is VarInsnNode && it.opcode == FLOAD && it.`var` == 4
			}
			val insertionPoint = instructions.getOrNull(fovLoad)?.previous
			val vanillaStart = instructions.indices
				.drop(fovLoad + 1)
				.firstOrNull {
					val node = instructions[it]
					node is VarInsnNode && node.opcode == ALOAD && node.`var` == 0
				}
			val vanillaEnd = vanillaStart?.let { start ->
				instructions.indices
					.drop(start)
					.firstOrNull {
						val node = instructions[it]
						node is VarInsnNode && node.opcode == FSTORE && node.`var` == 4
					}
			}
			if (insertionPoint == null || vanillaStart == null || vanillaEnd == null) {
				throw IllegalStateException(
					"Cannot locate the 1.8.9 FOV computation in ${method.name}${method.desc}"
				)
			}
			(vanillaStart - 1..vanillaEnd).forEach { method.instructions.remove(instructions[it]) }
			val mappings = RuntimeMappings.configured(ArtemisClient.mappings)
			val renderer = "net/minecraft/client/renderer/EntityRenderer"
			val rendererClass = mappings[renderer]
			val previousMultiplierField = mappings.field(renderer, "fovModifierHandPrev")
			val currentMultiplierField = mappings.field(renderer, "fovModifierHand")
			method.instructions.insert(
				insertionPoint,
				InsnList().apply {
					add(VarInsnNode(FLOAD, 4))
					add(VarInsnNode(ALOAD, 0))
					add(FieldInsnNode(GETFIELD, rendererClass, previousMultiplierField, "F"))
					add(VarInsnNode(ALOAD, 0))
					add(FieldInsnNode(GETFIELD, rendererClass, currentMultiplierField, "F"))
					add(VarInsnNode(FLOAD, 1))
					add(
						MethodInsnNode(
							INVOKESTATIC,
							Type.getInternalName(EntityRendererTransformer::class.java),
							"calculateFov",
							"(FFFF)F",
							false,
						)
					)
					add(VarInsnNode(FSTORE, 4))
				}
			)
		}

		/**
		 * Uses the custom sprint multiplier when enabled, otherwise vanilla frame interpolation.
		 */
		@JvmStatic
		fun calculateFov(
			baseFov: Float,
			previousMultiplier: Float,
			currentMultiplier: Float,
			partialTicks: Float,
		): Float {
			val mod = FieldOfViewMod.instance
				?: return FieldOfViewMod.interpolateFov(baseFov, previousMultiplier, currentMultiplier, partialTicks)
			val sprinting = mod.usesCustomFov &&
				ArtemisClient.version == GameVersion.ONE_EIGHT_NINE &&
				Minecraft.getMinecraft().thePlayer?.isSprinting == true
			return mod.calculateFov(baseFov, previousMultiplier, currentMultiplier, partialTicks, sprinting)
		}
	}
}
