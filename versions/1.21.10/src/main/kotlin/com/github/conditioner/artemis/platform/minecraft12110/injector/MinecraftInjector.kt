package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.CloseGameEvent
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.injection.Modify
import com.github.conditioner.artemis.platform.minecraft12110.ui.ArtemisScreen
import org.objectweb.asm.Opcodes.*
import org.objectweb.asm.tree.*

@Hook("net/minecraft/client/Minecraft")
internal object MinecraftInjector : Injector() {
	@JvmStatic
	@Inject("run", "()V", At("HEAD"))
	fun start() = ArtemisClient.initialize("1.21.10")

	@Modify("setScreen", "(Lnet/minecraft/client/gui/screens/Screen;)V")
	fun patchSetScreen(method: MethodNode) {
		if (hasCallback(method, "replaceScreen")) return
		method.requireInstructionFirst()
		method.instructions.insert(
			InsnList().apply {
				add(VarInsnNode(ALOAD, 1))
				add(callback("replaceScreen", "($ANY)$ANY"))
				add(TypeInsnNode(CHECKCAST, hookSymbols["net/minecraft/client/gui/screens/Screen"]))
				add(VarInsnNode(ASTORE, 1))
			},
		)
	}

	@JvmStatic
	fun replaceScreen(screen: Any?): Any? = ArtemisScreen.replacing(screen)

	@JvmStatic
	@Inject("tick", "()V", At("RETURN"))
	fun tick() {
		TickEvent().call()
	}

	@JvmStatic
	@Inject("destroy", "()V", At("HEAD"))
	fun close() {
		CloseGameEvent().call()
	}
}
