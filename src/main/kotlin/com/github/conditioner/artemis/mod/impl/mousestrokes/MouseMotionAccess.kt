package com.github.conditioner.artemis.mod.impl.mousestrokes

import net.minecraft.client.Minecraft
import org.lwjgl.opengl.Display

internal data class MouseMotionSample(val source: Any, val yaw: Double, val pitch: Double)

/** Game access stays inside sampling, never in HUD construction or static initialisation. */
internal object MouseMotionAccess {
	private val session = MouseMotionSession()

	fun sample(raw: Boolean): MouseMotionSample? {
		val client = Minecraft.getMinecraft()
		val world = client?.theWorld
		val player = client?.thePlayer
		if (
			world == null || player == null || client.currentScreen != null ||
			!client.inGameHasFocus || !Display.isActive()
		) {
			session.reset()
			return null
		}
		val source = session.source(world, player, client.session, raw)
		return if (raw) MouseMotionInput.sample(source)
		else MouseMotionSample(source, player.rotationYaw.toDouble(), player.rotationPitch.toDouble())
	}
}

/** Identity, not equality, defines a continuous stream of motion. */
internal class MouseMotionSession {
	private var world: Any? = null
	private var player: Any? = null
	private var session: Any? = null
	private var raw = false
	private var token: Any? = null

	fun source(world: Any, player: Any, session: Any, raw: Boolean): Any {
		if (token == null || this.world !== world || this.player !== player || this.session !== session || this.raw != raw) {
			this.world = world
			this.player = player
			this.session = session
			this.raw = raw
			token = Any()
		}
		return checkNotNull(token)
	}

	fun reset() {
		world = null
		player = null
		session = null
		token = null
	}
}
