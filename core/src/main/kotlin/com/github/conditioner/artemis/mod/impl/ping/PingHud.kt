package com.github.conditioner.artemis.mod.impl.ping

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color

class PingHud : HudMod({ ScreenPosition(0.15, ScreenPosition.INSET_Y, ScreenPosition.Anchor.TOP_LEFT) }), ModDescriptor by Companion {
	val updateRate = settings.double("updateRate", 1000.0, "Update Rate (ms)", 1000.0..5000.0)
	val format = settings.string("format", "#ping ms", "Format String")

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

	val tag = settings.colorStyle("tag", colorScheme.silver, "Ping Label Color")
	val ping = settings.colorStyle("ping", colorScheme.white, "Ping Color")

	override val look get() = super.look + format

	private val state = LatencyState { address -> ArtemisClient.platform.observations.ping(address) }
	private var singleplayer = false

	init {
		EventManager.register(this::updatePing)
	}

	private val parts: List<LatencyText>
		get() = state.parts(format.value, singleplayer, showPreview)

	override fun Canvas.render() {
		if (!showPreview && singleplayer && !showInSinglePlayer.value) return
		drawBackground()
		val current = if (showPreview) null else if (singleplayer) 0L else state.ping
		val rated = if (colorByValue.value && current != null) LatencyColor.forPing(current, ping.alpha.value) else null
		val y = HudElements.PADDING_Y
		parts.fold(HudElements.PADDING_X) { x, part ->
			when {
				!part.measured -> text(part.text, x, y, tag)
				rated != null -> text(part.text, x, y, rated)
				else -> text(part.text, x, y, ping)
			}
		}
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
		get() = HudElements.textWidth(parts.joinToString("") { it.text })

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
