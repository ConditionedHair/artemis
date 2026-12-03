package com.github.conditioner.artemis.feature.reach

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.GameVersion
import net.minecraft.client.Minecraft
import net.minecraft.entity.Entity
import net.minecraft.util.MovingObjectPosition
import net.minecraft.util.Vec3

object TargetDistanceAccess {
    val clientPlayer: Any?
        get() =
            if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE)
                Minecraft.getMinecraft().thePlayer
            else 0

    fun getEntityPositionEyes(entity: Any?): Any? =
        if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE)
            (entity as Entity).getPositionEyes(1.0F)
        else 0

    val lookAt: Any?
        get() =
            if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE)
                Minecraft.getMinecraft().objectMouseOver
            else null

    fun getDistance(hit: Any?, eyes: Any?): Double =
        if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE)
            (hit as MovingObjectPosition).hitVec.distanceTo(eyes as Vec3)
        else -1.0
}
