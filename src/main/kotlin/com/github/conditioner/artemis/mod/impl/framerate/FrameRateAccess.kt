package com.github.conditioner.artemis.mod.impl.framerate

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.GameVersion
import net.minecraft.client.Minecraft

object FrameRateAccess {
	val fps: Int
		get() =
			if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE) Minecraft.getDebugFPS() else -1
}
