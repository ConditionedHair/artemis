package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.CameraSample
import com.github.conditioner.artemis.platform.PingRequest
import com.github.conditioner.artemis.platform.LatencyConnection
import com.github.conditioner.artemis.platform.PotionEntry
import com.github.conditioner.artemis.platform.StatusPing
import com.github.conditioner.artemis.platform.PositionSample
import com.github.conditioner.artemis.platform.GameObservations
import com.github.conditioner.artemis.platform.EffectIcon
import net.minecraft.client.Minecraft

internal object Minecraft189GameObservations : GameObservations {
	override val fps: Int
		get() = Minecraft.getDebugFPS()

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

	override val activeEffects: List<PotionEntry>
		get() = Minecraft189Effects.active

	override val previewEffects: List<PotionEntry>
		get() = Minecraft189Effects.preview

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

	override val clientPlayer: Any?
		get() = Minecraft.getMinecraft().thePlayer

	override val targetDistance: Double?
		get() {
			val client = Minecraft.getMinecraft()
			val hit = client.objectMouseOver ?: return null
			return client.thePlayer?.getPositionEyes(1.0F)?.let(hit.hitVec::distanceTo)
		}

	override val camera: CameraSample?
		get() = Minecraft189Camera.sample()

	override val worldId: String?
		get() {
			val client = Minecraft.getMinecraft()
			if (client.theWorld == null) return null
			if (client.isSingleplayer) return client.integratedServer?.folderName?.let { "local/$it" }
			return client.currentServerData?.serverIP?.let { "server/${it.lowercase()}" }
		}

	override val hudHidden: Boolean
		get() = Minecraft.getMinecraft().gameSettings.hideGUI

	override val dead: Boolean
		get() = Minecraft.getMinecraft().thePlayer?.let { it.health <= 0f } == true

	override fun effectIcon(index: Int): EffectIcon = Minecraft189Effects.icon(index)

	override fun ping(address: String): PingRequest =
		StatusPing { Minecraft189StatusConnection.open(address, it) }
}
