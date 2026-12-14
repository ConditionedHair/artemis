package com.github.conditioner.artemis.mod.impl.reach

import com.github.conditioner.artemis.client.ArtemisClient

object TargetDistanceAccess {
	val clientPlayer: Any?
		get() = ArtemisClient.platform.observations.clientPlayer

	fun getEntityPositionEyes(entity: Any?): Any? = ArtemisClient.platform.observations.getEntityPositionEyes(entity)

	val lookAt: Any?
		get() = ArtemisClient.platform.observations.lookAt

	fun getDistance(hit: Any?, eyes: Any?): Double = ArtemisClient.platform.observations.getDistance(hit, eyes)
}
