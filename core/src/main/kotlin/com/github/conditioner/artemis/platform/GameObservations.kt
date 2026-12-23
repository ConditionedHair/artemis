package com.github.conditioner.artemis.platform

interface GameObservations {
	val fps: Int
	val position: PositionSample?
	val activeEffects: List<PotionEntry>
	val previewEffects: List<PotionEntry>
	val connection: LatencyConnection
	val clientPlayer: Any?
	val targetDistance: Double?

	fun effectIcon(index: Int): EffectIcon?

	fun ping(address: String): PingRequest
}
