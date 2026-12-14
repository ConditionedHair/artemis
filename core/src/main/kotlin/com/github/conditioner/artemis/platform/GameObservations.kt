package com.github.conditioner.artemis.platform

import com.github.conditioner.artemis.mod.impl.coordinates.PositionSample
import com.github.conditioner.artemis.mod.impl.latency.LatencyConnection
import com.github.conditioner.artemis.mod.impl.latency.PingRequest
import com.github.conditioner.artemis.mod.impl.potions.PotionEntry

/**
 * Game-thread observations copied into shared values. Re-read after world/player changes.
 * Defaults describe an unavailable world, allowing headless platforms to supply only their state.
 * Entity, eye-position and hit handles are opaque and must only be passed back to this adapter.
 */
interface GameObservations {
	val position: PositionSample? get() = null
	val fps: Int get() = -1
	val activeEffects: List<PotionEntry> get() = emptyList()
	/** Localised editor examples. These must never be installed on the live player. */
	val previewEffects: List<PotionEntry> get() = emptyList()
	fun effectIcon(index: Int): EffectIcon? = null
	val connection: LatencyConnection get() = LatencyConnection()
	val clientPlayer: Any? get() = null
	val lookAt: Any? get() = null

	fun getEntityPositionEyes(entity: Any?): Any? = null

	fun getDistance(hit: Any?, eyes: Any?): Double = -1.0

	/** Starts one status exchange; the caller owns ticking, timeout and closing it. */
	fun ping(address: String): PingRequest = error("Status ping is unavailable on this platform")
}
