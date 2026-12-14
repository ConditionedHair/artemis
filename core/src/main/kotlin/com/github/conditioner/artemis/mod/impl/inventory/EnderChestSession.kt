package com.github.conditioner.artemis.mod.impl.inventory

class EnderChestWindow<T : Any>(
	val identity: Any,
	val size: Int,
	val actualEnderInventory: Boolean,
	val matchesEnderTitle: Boolean,
	val slots: () -> List<T?>,
)

/** Pure identity/correlation policy; copies both on observation and when exposing a snapshot. */
class EnderChestSession<T : Any>(private val copy: (T) -> T) {
	private var world: Any? = null
	private var player: Any? = null
	private var connection: Any? = null
	private var pendingTicks = 0
	private var seenWindow: Any? = null
	private var trackedWindow: Any? = null
	private var snapshot: List<T?>? = null

	val contents: List<T?>?
		get() = snapshot?.map { it?.let(copy) }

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

	/** Observe the current window once per game tick. */
	fun tick(window: EnderChestWindow<T>?) {
		if (world == null || player == null || connection == null) return
		if (pendingTicks > 0) pendingTicks--
		observeWindow(window)
	}

	/** Closing is an observation boundary, not another tick of candidate expiry. */
	fun close(window: EnderChestWindow<T>) {
		if (world == null || player == null || connection == null) return
		observeWindow(window)
		observeWindow(null)
	}

	private fun observeWindow(window: EnderChestWindow<T>?) {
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
			// Any open container consumes the candidate, including rejected/renamed chests.
			pendingTicks = 0
		}
		if (window.identity === trackedWindow && window.size == 27) {
			val slots = window.slots()
			if (slots.size == 27) snapshot = slots.map { it?.let(copy) }
		}
	}

	fun reset() {
		world = null
		player = null
		connection = null
		pendingTicks = 0
		seenWindow = null
		trackedWindow = null
		snapshot = null
	}
}
