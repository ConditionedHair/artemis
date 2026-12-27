package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.RenderGuiEvent
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.injection.callsTo
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Camera
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Platform
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Splash
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.render.state.GuiRenderState
import org.joml.Matrix4f
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/GameRenderer")
internal object GameRendererInjector : Injector() {
	@Modify("render", "(Lnet/minecraft/client/DeltaTracker;Z)V")
	fun patchRender(method: MethodNode) {
		val calls = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
		val begin = calls.single { it.owner == hookSymbols[GUI_GRAPHICS] && it.name == "<init>" }
		val elements = begin.previous as FieldInsnNode
		check(elements.opcode == GETFIELD && begin.desc.endsWith("${elements.desc})V")) { "Expected GameRenderer to pass its GuiRenderState" }
		val store = generateSequence(begin.next) { it.next }.first { it.opcode >= 0 } as VarInsnNode
		check(store.opcode == ASTORE) { "Expected GameRenderer to save the new GuiGraphics" }
		val flush = method.callsTo(
			hookSymbols, "net/minecraft/client/gui/render/GuiRenderer", "render", "(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", expected = 1,
		).single()
		check(method.instructions.indexOf(store) < method.instructions.indexOf(flush))
		method.instructions.insertBefore(flush, InsnList().apply {
			add(VarInsnNode(ALOAD, store.`var`))
			add(VarInsnNode(ALOAD, 0))
			add(FieldInsnNode(GETFIELD, elements.owner, elements.name, elements.desc))
			add(callback("render", "(Ljava/lang/Object;Ljava/lang/Object;)V"))
		})
	}

	@Modify("renderLevel", "(Lnet/minecraft/client/DeltaTracker;)V")
	fun patchRenderLevel(method: MethodNode) {
		if (hasCallback(method, "captureCamera")) return
		val upload = method.callsTo(
			hookSymbols,
			"net/minecraft/client/renderer/PerspectiveProjectionMatrixBuffer",
			"getBuffer",
			"(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;",
			expected = 1,
		).single()
		method.instructions.insertBefore(upload, InsnList().apply {
			add(InsnNode(DUP))
			add(callback("captureCamera", "(Ljava/lang/Object;)V"))
		})
	}

	@JvmStatic
	fun captureCamera(projection: Any) = Minecraft12110Camera.capture(projection as Matrix4f)

	@JvmStatic
	fun render(graphics: Any, elements: Any) {
		val platform = ArtemisClient.platform as Minecraft12110Platform
		val game = Minecraft.getInstance()
		if (game.player != null && game.overlay == null) {
			platform.render(graphics as GuiGraphics, elements as GuiRenderState) { RenderGuiEvent().call() }
		}
		Minecraft12110Splash.draw(graphics as GuiGraphics, elements as GuiRenderState)
	}
}
