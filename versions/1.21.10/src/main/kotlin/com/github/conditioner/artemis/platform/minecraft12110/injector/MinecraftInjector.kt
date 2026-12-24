package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.CloseGameEvent
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Effect
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.ui.ArtemisScreen

@Hook("net/minecraft/client/Minecraft")
internal object MinecraftInjector : Injector() {
	@JvmStatic
	@Inject("run", "()V", At("HEAD"))
	fun start() = ArtemisClient.initialize("1.21.10")

	@JvmStatic
	@Inject("setScreen", "(Lnet/minecraft/client/gui/screens/Screen;)V", At("HEAD"), Effect.REPLACE_ARGUMENT, argument = 1)
	fun replaceScreen(game: Any, screen: Any?): Any? = ArtemisScreen.replacing(screen)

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
