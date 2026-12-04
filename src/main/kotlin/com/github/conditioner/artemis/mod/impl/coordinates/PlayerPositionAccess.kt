package com.github.conditioner.artemis.mod.impl.coordinates

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.GameVersion
import net.minecraft.client.Minecraft

object PlayerPositionAccess {
	internal fun sample(): PositionSample? {
		if (ArtemisClient.version != GameVersion.ONE_EIGHT_NINE) return null
		val client = Minecraft.getMinecraft() ?: return null
		val player = client.thePlayer ?: return null
		if (client.theWorld == null) return null
		val camera = client.renderViewEntity ?: player
		return PositionSample(
			player.posX, player.posY, player.posZ,
			camera.rotationYaw.toDouble(), camera.rotationPitch.toDouble(), player.dimension,
		)
	}
}
