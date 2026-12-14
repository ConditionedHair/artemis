package com.github.conditioner.artemis.mod.impl.latency

import com.github.conditioner.artemis.client.ArtemisClient

data class LatencyConnection(
	val session: Any? = null,
	val address: String? = null,
	val singleplayer: Boolean = false,
)

object NetworkLatencyAccess {
	internal fun connection(): LatencyConnection = ArtemisClient.platform.observations.connection

	internal fun ping(address: String): PingRequest = ArtemisClient.platform.observations.ping(address)
}
