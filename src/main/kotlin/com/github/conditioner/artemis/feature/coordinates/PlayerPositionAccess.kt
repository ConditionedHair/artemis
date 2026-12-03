package com.github.conditioner.artemis.feature.coordinates

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.GameVersion
import net.minecraft.client.Minecraft
import net.minecraft.entity.Entity

object PlayerPositionAccess {
    val clientPlayer: Any?
        get() =
            if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE)
                Minecraft.getMinecraft().thePlayer
            else 0

    fun getEntityX(entity: Any?): Double =
        if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE) (entity as Entity).posX else 0.0

    fun getEntityY(entity: Any?): Double =
        if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE) (entity as Entity).posY else 0.0

    fun getEntityZ(entity: Any?): Double =
        if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE) (entity as Entity).posZ else 0.0
}
