package com.github.conditioner.artemis.mod.impl.coordinates

import com.github.conditioner.artemis.client.ArtemisClient

object PlayerPositionAccess {
	internal fun sample(): PositionSample? = ArtemisClient.platform.observations.position
}
