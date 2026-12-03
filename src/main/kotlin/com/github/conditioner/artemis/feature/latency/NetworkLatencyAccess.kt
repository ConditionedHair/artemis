package com.github.conditioner.artemis.feature.latency

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.GameVersion
import net.minecraft.client.Minecraft

object NetworkLatencyAccess {
    val clientPing: Int
        get() {
            if (ArtemisClient.version != GameVersion.ONE_EIGHT_NINE) return -1
            val minecraft = Minecraft.getMinecraft()
            return minecraft.netHandler.getPlayerInfo(minecraft.thePlayer.uniqueID).responseTime
        }

    val clientPlayer: Any?
        get() =
            if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE)
                Minecraft.getMinecraft().thePlayer
            else null
}
