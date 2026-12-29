package com.github.conditioner.artemis.platform.minecraft189.injector

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.RenderGuiEvent
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.mod.VanillaOverrides
import com.github.conditioner.artemis.perf.FramePhaseHooks
import com.github.conditioner.artemis.platform.minecraft189.Minecraft189LegacyAnimations
import net.minecraft.client.Minecraft
import net.minecraft.entity.Entity
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/EntityRenderer")
internal object EntityRendererInjector : Injector() {
	@JvmStatic
	@Inject("updateCameraAndRender", "(FJ)V", At("RETURN"))
	fun callRenderGuiEvent() {
		RenderGuiEvent().call()
		FramePhaseHooks.frameEnd()
	}

	@Modify("getFOVModifier", "(FZ)F")
	fun patchGetFOVModifier(method: MethodNode) {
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
		val mappings = hookSymbols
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
				add(callback("calculateFov", "(FFFF)F"))
				add(VarInsnNode(FSTORE, 4))
			}
		)
	}

	@Modify("orientCamera", "(F)V")
	fun patchOrientCamera(method: MethodNode) = redirectEyeHeight(method)

	@Modify("renderWorldDirections", "(F)V")
	fun patchRenderWorldDirections(method: MethodNode) = redirectEyeHeight(method)

	private fun redirectEyeHeight(method: MethodNode) {
		if (hasCallback(method, "cameraEyeHeight")) return
		val eyeHeight =
			method.callsTo(hookSymbols, "net/minecraft/entity/Entity", "getEyeHeight", "()F", expected = 1).single()
		method.instructions.insertBefore(eyeHeight, VarInsnNode(FLOAD, 1))
		method.instructions.set(eyeHeight, callback("cameraEyeHeight", "(Ljava/lang/Object;F)F"))
	}

	@Modify("hurtCameraEffect", "(F)V")
	fun patchHurtCameraEffect(method: MethodNode) {
		if (hasCallback(method, "hurtShakeAngle")) return
		val sine = method.callsTo(hookSymbols, "net/minecraft/util/MathHelper", "sin", "(F)F", expected = 1).single()
		method.instructions.insertBefore(sine, callback("hurtShakeAngle", "(F)F"))
	}

	@JvmStatic
	fun cameraEyeHeight(viewer: Any, partialTicks: Float): Float =
		Minecraft189LegacyAnimations.eyeHeight(viewer as Entity, partialTicks)

	@JvmStatic
	fun hurtShakeAngle(vanilla: Float): Float = VanillaOverrides.hurtShakeAngle(vanilla)

	@JvmStatic
	fun calculateFov(
		baseFov: Float,
		previousMultiplier: Float,
		currentMultiplier: Float,
		partialTicks: Float,
	): Float {
		val sprinting = Minecraft.getMinecraft().thePlayer?.isSprinting == true
		return VanillaOverrides.fieldOfView(baseFov, previousMultiplier, currentMultiplier, partialTicks, sprinting)
	}
}
