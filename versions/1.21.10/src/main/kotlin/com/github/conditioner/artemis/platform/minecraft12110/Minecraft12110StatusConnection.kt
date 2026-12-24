package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.platform.StatusConnection
import com.github.conditioner.artemis.platform.StatusPing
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

internal class Minecraft12110StatusConnection private constructor(
	private val server: ServerAddress,
	private val active: Connection,
	private val ping: StatusPing,
) : StatusConnection {
	override fun request() {
		active.initiateServerboundStatusConnection(server.host, server.port, Listener())
		active.send(ServerboundStatusRequestPacket.INSTANCE)
	}

	override fun tick(): Boolean {
		if (active.isConnected) active.tick()
		else if (!active.isConnecting) {
			active.handleDisconnection()
			return false
		}
		return true
	}

	override fun close() = active.disconnect(Component.literal("Status ping finished"))

	private inner class Listener : ClientStatusPacketListener {
		override fun handleStatusResponse(packet: ClientboundStatusResponsePacket) =
			ping.answered { active.send(ServerboundPingRequestPacket(it)) }

		override fun handlePongResponse(packet: ClientboundPongResponsePacket) = ping.ponged()

		override fun onDisconnect(details: DisconnectionDetails) = ping.failed()

		override fun isAcceptingMessages(): Boolean = active.isConnected
	}

	companion object {
		fun open(address: String, ping: StatusPing): StatusConnection? {
			val server = ServerAddress.parseString(address)
			val resolved = ServerNameResolver.DEFAULT.resolveAddress(server).orElse(null) ?: return null
			if (ping.complete) return null
			val active = Connection.connectToServer(resolved.asInetSocketAddress(), false, null)
			return Minecraft12110StatusConnection(server, active, ping)
		}
	}
}
