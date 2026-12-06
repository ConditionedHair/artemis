package com.github.conditioner.artemis.platform.minecraft189.transform

import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.game.RenderGuiEvent
import com.github.conditioner.artemis.instrumentation.ClassTransformer
import com.github.conditioner.artemis.instrumentation.Hook
import com.github.conditioner.artemis.instrumentation.Patch
import com.github.conditioner.artemis.perf.FramePhaseHooks
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode

@Hook("net/minecraft/client/renderer/EntityRenderer")
open class WorldRendererTransformer : ClassTransformer() {
	companion object {
		@Patch(name = "updateCameraAndRender", desc = "(FJ)V")
		@JvmStatic
		fun transformUpdateCameraAndRender(method: MethodNode) {
			method.instructions.filter { it.opcode == Opcodes.RETURN }.forEach {
				method.instructions.insertBefore(
					it,
					MethodInsnNode(
						Opcodes.INVOKESTATIC,
						Type.getInternalName(WorldRendererTransformer::class.java),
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
	}
}
