package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.latency.PingRequest
import net.minecraft.client.multiplayer.resolver.ServerAddress
import net.minecraft.client.multiplayer.resolver.ServerNameResolver
import net.minecraft.network.Connection
import net.minecraft.network.DisconnectionDetails
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket
import net.minecraft.network.protocol.status.ClientStatusPacketListener
import net.minecraft.network.protocol.status.ClientboundStatusResponsePacket
import net.minecraft.network.protocol.status.ServerboundStatusRequestPacket

/** A single status exchange. The caller owns the deadline and calls [tick] on the client thread. */
internal class Minecraft12110StatusPing(address: String) : PingRequest {
	private val stateLock = Any()

	@Volatile private var connection: Connection? = null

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
		var opened: Connection? = null
		try {
			if (complete) return
			// SRV lookup and ordinary DNS resolution can block.
			val server = ServerAddress.parseString(address)
			val resolved = ServerNameResolver.DEFAULT.resolveAddress(server).orElse(null) ?: return finish(null)
			if (complete) return
			val connected = Connection.connectToServer(resolved.asInetSocketAddress(), false, null)
			opened = connected
			val accepted = synchronized(stateLock) {
				if (complete) false else {
					connection = connected
					true
				}
			}
			if (!accepted) return closeConnection(connected)
			connected.initiateServerboundStatusConnection(server.host, server.port, StatusListener(connected))
			connected.send(ServerboundStatusRequestPacket.INSTANCE)
		} catch (_: Exception) {
			finish(null)
			// A failure before publication still leaves the worker responsible for cleanup.
			opened?.let(::closeConnection)
		}
	}

	override fun tick() {
		if (complete) return
		val active = connection ?: return
		try {
			if (active.isConnected) {
				active.tick()
			} else if (!active.isConnecting) {
				active.handleDisconnection()
				finish(null)
			}
		} catch (_: Exception) {
			finish(null)
		}
	}

	override fun close() = finish(null)

	private fun finish(value: Long?) {
		val active = synchronized(stateLock) {
			if (complete) return
			result = value
			complete = true
			connection.also { connection = null }
		}
		// Closing waits for Netty: never hold stateLock across this call.
		active?.let(::closeConnection)
	}

	private fun closeConnection(active: Connection) {
		try {
			active.disconnect(Component.literal("Status ping finished"))
		} catch (_: Exception) {
			// Cleanup must not replace a completed result or escape from close().
		}
	}

	private inner class StatusListener(private val active: Connection) : ClientStatusPacketListener {
		// Status callbacks run serially on the connection's event loop, not in tick().
		private var sentAt: Long? = null

		override fun handleStatusResponse(packet: ClientboundStatusResponsePacket) {
			if (complete || sentAt != null) return
			try {
				val now = System.nanoTime()
				sentAt = now
				active.send(ServerboundPingRequestPacket(now))
			} catch (_: Exception) {
				finish(null)
			}
		}

		override fun handlePongResponse(packet: ClientboundPongResponsePacket) {
			finish(sentAt?.let { (System.nanoTime() - it) / 1_000_000L })
		}

		override fun onDisconnect(details: DisconnectionDetails) = finish(null)

		override fun isAcceptingMessages(): Boolean = active.isConnected
	}
}
