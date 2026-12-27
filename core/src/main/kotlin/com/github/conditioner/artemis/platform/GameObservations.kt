package com.github.conditioner.artemis.platform

interface GameObservations {
	val fps: Int
	val position: PositionSample?
	val activeEffects: List<PotionEntry>
	val previewEffects: List<PotionEntry>
	val connection: LatencyConnection
	val clientPlayer: Any?
	val targetDistance: Double?
	val camera: CameraSample?
	val worldId: String?
	val hudHidden: Boolean
	val dead: Boolean

	fun effectIcon(index: Int): EffectIcon?

	fun ping(address: String): PingRequest
}
