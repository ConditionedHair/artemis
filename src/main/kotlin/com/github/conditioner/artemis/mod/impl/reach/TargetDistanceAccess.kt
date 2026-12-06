package com.github.conditioner.artemis.mod.impl.reach

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.platform.GameVersion
import net.minecraft.client.Minecraft
import net.minecraft.entity.Entity
import net.minecraft.util.MovingObjectPosition
import net.minecraft.util.Vec3

object TargetDistanceAccess {
	private inline fun <T> on189(fallback: T, block: () -> T): T =
		if (ArtemisClient.version == GameVersion.ONE_EIGHT_NINE) block() else fallback

	val clientPlayer: Any?
		get() = on189(0) { Minecraft.getMinecraft().thePlayer }

	fun getEntityPositionEyes(entity: Any?): Any? = on189(0) {
		(entity as Entity).getPositionEyes(1.0F)
	}

	val lookAt: Any?
		get() = on189(null) { Minecraft.getMinecraft().objectMouseOver }

	fun getDistance(hit: Any?, eyes: Any?): Double = on189(-1.0) {
		(hit as MovingObjectPosition).hitVec.distanceTo(eyes as Vec3)
	}
}
