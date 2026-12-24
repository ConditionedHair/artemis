package com.github.conditioner.artemis.mod.impl.inventory

import com.github.conditioner.artemis.platform.EnderChestWindow
import com.github.conditioner.artemis.platform.GameItemStack

class EnderChestSession {
	private var world: Any? = null
	private var player: Any? = null
	private var connection: Any? = null
	private var pendingTicks = 0
	private var seenWindow: Any? = null
	private var trackedWindow: Any? = null

	var contents: List<GameItemStack?>? = null
		private set

	fun retainSession(world: Any?, player: Any?, connection: Any?) {
		if (
			world == null || player == null || connection == null ||
			this.world !== world || this.player !== player || this.connection !== connection
		) reset()
		this.world = world
		this.player = player
		this.connection = connection
	}

	fun useTarget(enderChest: Boolean) {
		pendingTicks = if (enderChest) 20 else 0
	}

	fun tick(window: EnderChestWindow?) {
		if (world == null || player == null || connection == null) return
		if (pendingTicks > 0) pendingTicks--
		observeWindow(window)
	}

	fun close(window: EnderChestWindow) {
		if (world == null || player == null || connection == null) return
		observeWindow(window)
		observeWindow(null)
	}

	private fun observeWindow(window: EnderChestWindow?) {
		if (window == null) {
			seenWindow = null
			trackedWindow = null
			return
		}
		if (window.identity !== seenWindow) {
			seenWindow = window.identity
			trackedWindow =
				if (
					window.size == 27 &&
					(window.actualEnderInventory ||
						(window.matchesEnderTitle && pendingTicks > 0))
				) window.identity else null
			pendingTicks = 0
		}
		if (window.identity === trackedWindow && window.size == 27) {
			val slots = window.slots()
			if (slots.size == 27) contents = slots
		}
	}

	fun reset() {
		world = null
		player = null
		connection = null
		pendingTicks = 0
		seenWindow = null
		trackedWindow = null
		contents = null
	}
}
