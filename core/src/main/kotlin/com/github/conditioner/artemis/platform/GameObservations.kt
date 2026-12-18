package com.github.conditioner.artemis.platform

import com.github.conditioner.artemis.mod.impl.coordinates.PositionSample
import com.github.conditioner.artemis.mod.impl.latency.LatencyConnection
import com.github.conditioner.artemis.mod.impl.latency.PingRequest
import com.github.conditioner.artemis.mod.impl.potions.PotionEntry

interface GameObservations {
	val position: PositionSample? get() = null
	val fps: Int get() = -1
	val activeEffects: List<PotionEntry> get() = emptyList()
	val previewEffects: List<PotionEntry> get() = emptyList()
	fun effectIcon(index: Int): EffectIcon? = null
	val connection: LatencyConnection get() = LatencyConnection()
	val clientPlayer: Any? get() = null
	val lookAt: Any? get() = null

	fun getEntityPositionEyes(entity: Any?): Any? = null

	fun getDistance(hit: Any?, eyes: Any?): Double = -1.0

	fun ping(address: String): PingRequest = error("Status ping is unavailable on this platform")
}
