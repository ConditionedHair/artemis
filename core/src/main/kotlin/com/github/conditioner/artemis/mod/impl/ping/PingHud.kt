package com.github.conditioner.artemis.mod.impl.ping

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.render.Canvas
import java.awt.Color

class PingHud : HudMod(), ModDescriptor by Companion {
	val updateRate = settings.double("updateRate", 1000.0, "Update Rate (ms)", 1000.0..5000.0)
	val format = settings.string("format", "#pingms", "Format String")

	init {
		settings.hint("#ping: current, #avg: average, #high: highest")
	}

	val showInSinglePlayer = settings.boolean("showInSinglePlayer", true, "Show in Single Player")
	val colorByValue = settings.boolean("colorByValue", false, "Color By Value")

	init {
		settings.group()
		settings.show(background, "Background Color")
		settings.show(backgroundRadius, "Background Radius", 0.0..16.0)
	}

	val ping = settings.colorStyle("ping", Color.WHITE, "Ping Color")

	private val state = LatencyState { address -> ArtemisClient.platform.observations.ping(address) }
	private var singleplayer = false

	init {
		EventManager.register(this::updatePing)
	}

	private val text: String
		get() = state.text(format.value, singleplayer, showPreview)

	override fun Canvas.render() {
		if (!showPreview && singleplayer && !showInSinglePlayer.value) return
		drawBackground()
		val current = if (showPreview) null else if (singleplayer) 0L else state.ping
		val inset = HudElements.TEXT_PADDING
		if (colorByValue.value && current != null) text(text, inset, inset, LatencyColor.forPing(current, ping.alpha.value))
		else text(text, inset, inset, ping)
	}

	fun updatePing(event: TickEvent) {
		val connection = ArtemisClient.platform.observations.connection
		singleplayer = connection.singleplayer
		state.tick(
			System.nanoTime() / 1_000_000,
			connection.session,
			connection.address,
			enabled.value && !showPreview,
			updateRate.value.toLong(),
		)
	}

	override val width: Double
		get() = HudElements.textWidth(text)

	override val height: Double
		get() = HudElements.textHeight()

	companion object : ModDescriptor {
		override val id = "Ping"
		override val previousIds = listOf("PingDisplay")
		override val displayName = "Ping"
		override val description = "Round-trip latency to the server."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
