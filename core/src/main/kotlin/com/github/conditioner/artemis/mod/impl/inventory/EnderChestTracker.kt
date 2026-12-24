package com.github.conditioner.artemis.mod.impl.inventory

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.CloseGameEvent
import com.github.conditioner.artemis.event.impl.ContainerCloseEvent
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.platform.GameItemStack

object EnderChestTracker {
	private val session = EnderChestSession()

	val contents: List<GameItemStack?>?
		get() {
			retainSession()
			return session.contents
		}

	fun registerEvents() {
		EventManager.register<TickEvent> { tick() }
		EventManager.register<ContainerCloseEvent> { close(it.screen) }
		EventManager.register<CloseGameEvent> { session.reset() }
	}

	fun useTarget(enderChest: Boolean) {
		retainSession()
		session.useTarget(enderChest)
	}

	private fun tick() {
		retainSession()
		val screen = ArtemisClient.platform.currentScreen
		val window = ArtemisClient.platform.enderChest.window(screen)
		if (screen != null && window == null) session.useTarget(false)
		session.tick(window)
	}

	private fun close(screen: Any) {
		val window = ArtemisClient.platform.enderChest.window(screen) ?: return
		retainSession()
		session.close(window)
	}

	private fun retainSession() {
		val platform = ArtemisClient.platform
		val observations = platform.observations
		session.retainSession(platform.enderChest.world, observations.clientPlayer, observations.connection.session)
	}
}
