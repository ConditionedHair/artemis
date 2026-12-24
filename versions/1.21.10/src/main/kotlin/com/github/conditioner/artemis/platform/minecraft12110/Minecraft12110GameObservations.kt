package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.platform.EffectIcon
import com.github.conditioner.artemis.platform.GameObservations
import com.github.conditioner.artemis.platform.LatencyConnection
import com.github.conditioner.artemis.platform.PingRequest
import com.github.conditioner.artemis.platform.PositionSample
import com.github.conditioner.artemis.platform.PotionEntry
import com.github.conditioner.artemis.platform.StatusPing
import net.minecraft.client.Minecraft
import net.minecraft.world.level.Level

internal object Minecraft12110GameObservations : GameObservations {
	override val fps: Int
		get() = Minecraft.getInstance().fps

	override val position: PositionSample?
		get() {
			val client = Minecraft.getInstance()
			val player = client.player ?: return null
			val level = client.level ?: return null
			val camera = client.cameraEntity ?: player
			val dimension = when (level.dimension()) {
				Level.NETHER -> -1
				Level.END -> 1
				else -> 0
			}
			return PositionSample(
				player.x, player.y, player.z,
				camera.yRot.toDouble(), camera.xRot.toDouble(), dimension,
			)
		}

	override val activeEffects: List<PotionEntry>
		get() = Minecraft12110Effects.active

	override val previewEffects: List<PotionEntry>
		get() = Minecraft12110Effects.preview

	override val connection: LatencyConnection
		get() {
			val client = Minecraft.getInstance()
			val listener = client.connection
			if (listener == null || client.level == null) return LatencyConnection()
			val local = client.isLocalServer
			return LatencyConnection(listener, if (local) null else client.currentServer?.ip, local)
		}

	override val clientPlayer: Any?
		get() = Minecraft.getInstance().player

	override val targetDistance: Double?
		get() {
			val client = Minecraft.getInstance()
			val hit = client.hitResult ?: return null
			return client.player?.getEyePosition(1f)?.let(hit.location::distanceTo)
		}

	override fun effectIcon(index: Int): EffectIcon? = Minecraft12110Effects.icon(index)

	override fun ping(address: String): PingRequest =
		StatusPing { Minecraft12110StatusConnection.open(address, it) }
}
