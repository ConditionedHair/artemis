package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.game.RenderGuiEvent
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110Platform
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/renderer/GameRenderer")
internal object GameRendererInjector : Injector() {
	@Modify("render", "(Lnet/minecraft/client/DeltaTracker;Z)V")
	fun patchRender(method: MethodNode) {
		val calls = method.instructions.toArray().filterIsInstance<MethodInsnNode>()
		val begin = calls.single { it.owner == "gdd" && it.name == "<init>" }
		val store = generateSequence(begin.next) { it.next }.first { it.opcode >= 0 } as VarInsnNode
		check(store.opcode == ASTORE) { "Expected GameRenderer to save the new GuiGraphics" }
		val flush = calls.single { it.owner == "gjx" && it.name == "a" && it.desc == "(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V" }
		check(method.instructions.indexOf(store) < method.instructions.indexOf(flush))
		method.instructions.insertBefore(flush, InsnList().apply {
			add(VarInsnNode(ALOAD, store.`var`))
			add(callback("render", "(Ljava/lang/Object;)V"))
		})
	}

	@JvmStatic
	fun render(graphics: Any) {
		val platform = ArtemisClient.platform as Minecraft12110Platform
		val game = Minecraft.getInstance()
		if (game.player != null && game.overlay == null) {
			platform.render(graphics as GuiGraphics) { RenderGuiEvent().call() }
		}
	}
}
