package com.github.conditioner.artemis.mod.impl.latency

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SettingsLabel
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.control.TextSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class LatencyHud : HudMod(), ModDescriptor by Companion {
	val format = settings.string("format", "#pingms")
	val updateRate = settings.double("updateRate", 1000.0)
	val showInSinglePlayer = settings.boolean("showInSinglePlayer", true)
	val colorByValue = settings.boolean("colorByValue", false)
	val ping = settings.colorStyle("ping", Color.WHITE)

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(
				8.0,
				SliderSettingControl("Update Rate (ms)", updateRate, 1000.0, 5000.0),
				TextSettingControl("Format String", format),
				SettingsLabel("#ping: current, #avg: average, #high: highest"),
				BooleanSettingControl("Show in Single Player", showInSinglePlayer),
				BooleanSettingControl("Color By Value", colorByValue),
			),
			SettingsGroup(
				8.0,
				ColorSettingControl("Background Color", background),
				SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0),
				ColorSettingControl("Ping Color", ping),
			),
		)

	private val state = LatencyState { address -> ArtemisClient.platform.observations.ping(address) }
	private var singleplayer = false

	init {
		EventManager.register(this, this::updatePing)
	}

	private val text: String
		get() = state.text(format.value, singleplayer, showPreview)

	override fun buildContent(group: ElementGroup) {
		if (!showPreview && singleplayer && !showInSinglePlayer.value) return
		HudElements.addBackground(this, group)
		val current = if (showPreview) null else if (singleplayer) 0L else state.ping
		val x = HudElements.TEXT_PADDING
		val y = HudElements.TEXT_PADDING
		val value = if (colorByValue.value && current != null)
			TextElement("ping", text, x, y, 1.0, 1.0, LatencyColor.forPing(current, ping.alpha.value))
		else HudElements.text(ping, "ping", text, x, y)
		group.addChild(MultiTextElement("text", 0.0, 0.0, 1.0, 1.0, Color.WHITE, value))
	}

	open fun updatePing(event: TickEvent) {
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
		override val displayName = "Ping"
		override val description get() = "Round-trip latency to the server."
		override val id = "PingDisplay"
		override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
	}
}
