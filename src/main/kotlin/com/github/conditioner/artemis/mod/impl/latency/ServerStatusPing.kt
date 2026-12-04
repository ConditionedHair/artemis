package com.github.conditioner.artemis.mod.impl.latency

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

internal interface PingRequest : AutoCloseable {
	val complete: Boolean
	val result: Long?

	fun tick()
}

/** A single status exchange. The caller owns the deadline and calls [tick] on the client thread. */
internal class ServerStatusPing(address: String) : PingRequest {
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
			// Both SRV lookup and ordinary DNS resolution can block.
			val server = ServerAddress.fromString(address)
			val host = server.ip
			val resolved = InetAddress.getByName(host)
			if (complete) return
			val connected = NetworkManager.createNetworkManagerAndConnect(resolved, server.port, false)
			manager = connected
			connected.setNetHandler(StatusHandler(connected))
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
			// A failure before publication still leaves the worker responsible for cleanup.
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
		// closeChannel waits for Netty: never hold stateLock across this call.
		manager?.let(::closeConnection)
	}

	private fun closeConnection(manager: NetworkManager) {
		try {
			manager.closeChannel(ChatComponentText("Status ping finished"))
		} catch (_: Exception) {
			// Cleanup must not replace a completed result or escape from close().
		}
	}

	private inner class StatusHandler(private val manager: NetworkManager) : INetHandlerStatusClient {
		// Status callbacks run serially on the connection's Netty event loop, not in tick().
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
