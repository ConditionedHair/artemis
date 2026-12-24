package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.platform.StatusConnection
import com.github.conditioner.artemis.platform.StatusPing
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

internal class Minecraft189StatusConnection private constructor(
	private val server: ServerAddress,
	private val manager: NetworkManager,
) : StatusConnection {
	override fun request() {
		manager.sendPacket(C00Handshake(47, server.ip, server.port, EnumConnectionState.STATUS))
		manager.sendPacket(C00PacketServerQuery())
	}

	override fun tick(): Boolean {
		if (manager.isChannelOpen) {
			manager.processReceivedPackets()
			return true
		}
		manager.checkDisconnected()
		return false
	}

	override fun close() = manager.closeChannel(ChatComponentText("Status ping finished"))

	private class Handler(private val ping: StatusPing, private val manager: NetworkManager) : INetHandlerStatusClient {
		override fun handleServerInfo(packet: S00PacketServerInfo) = ping.answered { manager.sendPacket(C01PacketPing(it)) }

		override fun handlePong(packet: S01PacketPong) = ping.ponged()

		override fun onDisconnect(reason: IChatComponent) = ping.failed()
	}

	companion object {
		fun open(address: String, ping: StatusPing): StatusConnection? {
			val server = ServerAddress.fromString(address)
			val resolved = InetAddress.getByName(server.ip)
			if (ping.complete) return null
			val manager = NetworkManager.createNetworkManagerAndConnect(resolved, server.port, false)
			manager.netHandler = Handler(ping, manager)
			return Minecraft189StatusConnection(server, manager)
		}
	}
}
