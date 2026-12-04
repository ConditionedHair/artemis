package com.github.conditioner.artemis.mod.impl.latency

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.GameVersion
import net.minecraft.client.Minecraft

internal data class LatencyConnection(
	val session: Any? = null,
	val address: String? = null,
	val singleplayer: Boolean = false,
)

object NetworkLatencyAccess {
	internal fun connection(): LatencyConnection {
		if (ArtemisClient.version != GameVersion.ONE_EIGHT_NINE) return LatencyConnection()
		val minecraft = Minecraft.getMinecraft()
		if (minecraft.theWorld == null) return LatencyConnection()
		val local = minecraft.isSingleplayer
		return LatencyConnection(
			minecraft.netHandler,
			if (local) null else minecraft.currentServerData?.serverIP,
			local,
		)
	}
}
