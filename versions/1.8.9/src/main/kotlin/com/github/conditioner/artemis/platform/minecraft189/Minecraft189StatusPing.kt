package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.latency.PingRequest
import java.net.InetAddress
import net.minecraft.client.multiplayer.ServerAddress
import net.minecraft.network.EnumConnectionState
import net.minecraft.network.NetworkManager
import net.minecraft.network.handshake.client.C00Handshake
import net.minecraft.network.status.INetHandlerStatusClient
import net.minecraft.network.status.client.C00PacketServerQuery
import net.minecraft.network.status.client.C01PacketPing
import net.minecraft.network.status.server.S00PacketServerInfo
import net.minecraft.network.status.server.S01PacketPong
import net.minecraft.util.ChatComponentText
import net.minecraft.util.IChatComponent

internal class Minecraft189StatusPing(address: String) : PingRequest {
	private val stateLock = Any()

	@Volatile private var connection: NetworkManager? = null

	@Volatile
	override var complete = false
		private set

	@Volatile
	override var result: Long? = null
		private set

	init {
		try {
			Thread({ connect(address) }, "Artemis-status-ping").apply { isDaemon = true }.start()
		} catch (_: Exception) {
			finish(null)
		}
	}

	private fun connect(address: String) {
		var manager: NetworkManager? = null
		try {
			if (complete) return
			val server = ServerAddress.fromString(address)
			val host = server.ip
			val resolved = InetAddress.getByName(host)
			if (complete) return
			val connected = NetworkManager.createNetworkManagerAndConnect(resolved, server.port, false)
			manager = connected
			connected.netHandler = StatusHandler(connected)
			val accepted =
				synchronized(stateLock) {
					if (complete) false
					else {
						connection = connected
						true
					}
				}
			if (!accepted) {
				closeConnection(connected)
				return
			}
			connected.sendPacket(C00Handshake(47, host, server.port, EnumConnectionState.STATUS))
			connected.sendPacket(C00PacketServerQuery())
		} catch (_: Exception) {
			finish(null)
			manager?.let(::closeConnection)
		}
	}

	override fun tick() {
		if (complete) return
		val manager = connection ?: return
		try {
			if (manager.isChannelOpen) {
				manager.processReceivedPackets()
			} else {
				manager.checkDisconnected()
				finish(null)
			}
		} catch (_: Exception) {
			finish(null)
		}
	}

	override fun close() = finish(null)

	private fun finish(value: Long?) {
		val manager =
			synchronized(stateLock) {
				if (complete) return
				result = value
				complete = true
				connection.also { connection = null }
			}
		manager?.let(::closeConnection)
	}

	private fun closeConnection(manager: NetworkManager) {
		try {
			manager.closeChannel(ChatComponentText("Status ping finished"))
		} catch (_: Exception) {
		}
	}

	private inner class StatusHandler(private val manager: NetworkManager) : INetHandlerStatusClient {
		private var sentAt: Long? = null

		override fun handleServerInfo(packet: S00PacketServerInfo) {
			if (complete || sentAt != null) return
			try {
				val now = System.nanoTime()
				sentAt = now
				manager.sendPacket(C01PacketPing(now))
			} catch (_: Exception) {
				finish(null)
			}
		}

		override fun handlePong(packet: S01PacketPong) {
			val start = sentAt
			finish(start?.let { (System.nanoTime() - it) / 1_000_000L })
		}

		override fun onDisconnect(reason: IChatComponent) = finish(null)
	}
}
