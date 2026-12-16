package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.coordinates.PositionSample
import com.github.conditioner.artemis.mod.impl.latency.LatencyConnection
import com.github.conditioner.artemis.mod.impl.latency.PingRequest
import com.github.conditioner.artemis.mod.impl.potions.PotionEntry
import com.github.conditioner.artemis.platform.GameObservations
import com.github.conditioner.artemis.platform.EffectIcon
import net.minecraft.client.Minecraft
import net.minecraft.entity.Entity
import net.minecraft.potion.Potion
import net.minecraft.util.MovingObjectPosition
import net.minecraft.util.StatCollector
import net.minecraft.util.Vec3

/** Minecraft 1.8.9 observations. No live game object escapes except opaque targeting/session handles. */
class Minecraft189GameObservations : GameObservations {
	override fun effectIcon(index: Int): EffectIcon = EffectIcon(
		"textures/gui/container/inventory.png",
		(index % 8 * 18).toDouble(), (198 + index / 8 * 18).toDouble(),
		18.0, 18.0, 256.0, 256.0,
	)
	override val position: PositionSample?
		get() {
			val client = Minecraft.getMinecraft() ?: return null
			val player = client.thePlayer ?: return null
			if (client.theWorld == null) return null
			val camera = client.renderViewEntity ?: player
			return PositionSample(
				player.posX, player.posY, player.posZ,
				camera.rotationYaw.toDouble(), camera.rotationPitch.toDouble(), player.dimension,
			)
		}

	override val fps: Int get() = Minecraft.getDebugFPS()

	override val activeEffects: List<PotionEntry>
		get() {
			val player = Minecraft.getMinecraft().thePlayer ?: return emptyList()
			return player.activePotionEffects.mapNotNull { effect ->
				val potion = Potion.potionTypes.getOrNull(effect.potionID) ?: return@mapNotNull null
				PotionEntry(
					effect.potionID,
					StatCollector.translateToLocal(potion.name),
					effect.duration,
					effect.amplifier and 255,
					if (potion.hasStatusIcon()) potion.statusIconIndex else null,
					potion.isBadEffect,
					effect.isAmbient,
					effect.isPotionDurationMax,
				)
			}
		}

	override val previewEffects: List<PotionEntry>
		get() = listOf(Triple(1, 2400, 0), Triple(5, 900, 1), Triple(19, 160, 0)).mapNotNull {
			(id, ticks, amplifier) ->
			val potion = Potion.potionTypes.getOrNull(id) ?: return@mapNotNull null
			PotionEntry(
				id,
				StatCollector.translateToLocal(potion.name),
				ticks,
				amplifier,
				if (potion.hasStatusIcon()) potion.statusIconIndex else null,
				potion.isBadEffect,
			)
		}

	override val connection: LatencyConnection
		get() {
			val client = Minecraft.getMinecraft()
			if (client.theWorld == null) return LatencyConnection()
			val local = client.isSingleplayer
			return LatencyConnection(
				client.netHandler,
				if (local) null else client.currentServerData?.serverIP,
				local,
			)
		}

	override fun ping(address: String): PingRequest = Minecraft189StatusPing(address)

	override val clientPlayer: Any? get() = Minecraft.getMinecraft().thePlayer
	override val lookAt: Any? get() = Minecraft.getMinecraft().objectMouseOver

	override fun getEntityPositionEyes(entity: Any?): Any? = (entity as Entity).getPositionEyes(1.0F)

	override fun getDistance(hit: Any?, eyes: Any?): Double =
		(hit as MovingObjectPosition).hitVec.distanceTo(eyes as Vec3)
}
