package com.github.conditioner.artemis.mod.impl.framerate

import com.github.conditioner.artemis.client.ArtemisClient

object FrameRateAccess {
	val fps: Int
		get() = ArtemisClient.platform.observations.fps
}
