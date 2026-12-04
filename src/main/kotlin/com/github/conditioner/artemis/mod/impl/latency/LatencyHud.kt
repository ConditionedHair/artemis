package com.github.conditioner.artemis.mod.impl.latency

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.game.TickEvent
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

open class LatencyHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor {
	private val state = LatencyState(::ServerStatusPing)
	private var singleplayer = false

	init {
		EventManager.register(this, this::updatePing)
	}

	private val text: String
		get() = state.text(settings.get("format", String::class.java), singleplayer, showPreview)

	override fun buildContent(group: ElementGroup) {
		if (!showPreview && singleplayer && !settings.getBoolean("showinsingleplayer")) return
		HudElements.addBackground(this, group)
		val ping = if (showPreview) null else if (singleplayer) 0L else state.ping
		val x = HudElements.TEXT_PADDING
		val y = HudElements.TEXT_PADDING
		val value = if (settings.getBoolean("colorbyvalue") && ping != null)
			TextElement("ping", text, x, y, 1.0, 1.0, LatencyColor.forPing(ping, settings.getInt("pingalpha")))
		else HudElements.text(settings, "ping", text, x, y, "ping")
		group.addChild(MultiTextElement("text", 0.0, 0.0, 1.0, 1.0, Color.WHITE, value))
	}

	open fun updatePing(event: TickEvent) {
		val connection = NetworkLatencyAccess.connection()
		singleplayer = connection.singleplayer
		state.tick(
			System.nanoTime() / 1_000_000,
			connection.session,
			connection.address,
			settings.getBoolean("enabled") && !showPreview,
			settings.getDouble("updaterate").toLong(),
		)
	}

	override val width: Double
		get() = HudElements.textWidth(text)

	override val height: Double
		get() = HudElements.textHeight()

	override val displayName: String = "Ping"

	override val id: String = "PingDisplay"

	override val supportedVersions: Array<String>
		get() = arrayOf("1.8.9")

	companion object {
		private val defaultSettings = createDefaultSettings()
		private val defaultSettingsSections = createSettingsSections()

		private fun createDefaultSettings(): HashMap<String, Any> =
			hashMapOf(
				"format" to "#pingms",
				"updaterate" to 1000.0,
				"showinsingleplayer" to true,
				"colorbyvalue" to false,
				"backgroundcolor" to Color(0, 0, 0),
				"backgroundchroma" to false,
				"backgroundalpha" to 128,
				"pingcolor" to Color.WHITE,
				"pingchroma" to false,
				"pingalpha" to 255,
			)

		private fun createSettingsSections(): ArrayList<SettingsSection> =
			arrayListOf(
				SettingsGroup(
					8.0,
					SliderSettingControl("Update Rate (ms)", "updaterate", 1000.0, 5000.0),
					TextSettingControl("Format String", "format"),
					SettingsLabel("#ping: current, #avg: average, #high: highest"),
					BooleanSettingControl("Show in Single Player", "showinsingleplayer"),
					BooleanSettingControl("Color By Value", "colorbyvalue"),
				),
				SettingsGroup(
					8.0,
					ColorSettingControl("Background Color", "backgroundcolor", "backgroundalpha", "backgroundchroma"),
					SliderSettingControl("Background Radius", "backgroundradius", 0.0, 16.0),
					ColorSettingControl("Ping Color", "pingcolor", "pingalpha", "pingchroma"),
				),
			)
	}
}
