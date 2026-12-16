package com.github.conditioner.artemis.platform.minecraft12110.injector

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.call
import com.github.conditioner.artemis.event.impl.game.TickEvent
import com.github.conditioner.artemis.injection.At
import com.github.conditioner.artemis.injection.Hook
import com.github.conditioner.artemis.injection.Inject
import com.github.conditioner.artemis.injection.Injector
import com.github.conditioner.artemis.platform.minecraft12110.Minecraft12110EnderChestTracker

@Hook("net/minecraft/client/Minecraft")
internal object MinecraftInjector : Injector() {
	@JvmStatic
	@Inject("run", "()V", At("HEAD"))
	fun start() = ArtemisClient.initialize("1.21.10")

	@JvmStatic
	@Inject("tick", "()V", At("RETURN"))
	fun tick() {
		Minecraft12110EnderChestTracker.tick()
		TickEvent().call()
	}
}
