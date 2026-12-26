package com.github.conditioner.artemis.mod.impl.latency

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SettingsLabel
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

class LatencyHud : HudMod(), ModDescriptor by Companion {
	val format = settings.string("format", "#pingms")
	val updateRate = settings.double("updateRate", 1000.0)
	val showInSinglePlayer = settings.boolean("showInSinglePlayer", true)
	val colorByValue = settings.boolean("colorByValue", false)
	val ping = settings.colorStyle("ping", Color.WHITE)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(
				SliderSettingControl("Update Rate (ms)", updateRate, 1000.0, 5000.0),
				TextSettingControl("Format String", format),
				SettingsLabel("#ping: current, #avg: average, #high: highest"),
				BooleanSettingControl("Show in Single Player", showInSinglePlayer),
				BooleanSettingControl("Color By Value", colorByValue),
			),
			SettingsGroup(
				ColorSettingControl("Background Color", background),
				SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0),
				ColorSettingControl("Ping Color", ping),
			),
		)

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
		override val id = "PingDisplay"
		override val displayName = "Ping"
		override val description = "Round-trip latency to the server."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

	}
}
