package com.github.conditioner.artemis.mod.impl.latency

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.game.TickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class LatencyHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor {
	private var ping = 0

	init {
		EventManager.register(this, this::updatePing)
	}

	override fun buildContent(group: ElementGroup) {
		HudElements.addBackground(this, group)
		HudElements.addCenteredValue(this, group, ping.toString(), "ping", "Ping: ", " ms")
	}

	open fun updatePing(event: TickEvent) {
		ping = if (NetworkLatencyAccess.clientPlayer != null) NetworkLatencyAccess.clientPing else 0
	}

	override val width: Double
		get() = HudElements.textWidth(HudElements.valueText(settings, ping.toString(), "Ping: ", " ms"))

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
				"mode" to 0,
				"backgroundcolor" to Color(0, 0, 0),
				"backgroundchroma" to false,
				"backgroundalpha" to 128,
				"tagcolor" to Color.WHITE,
				"tagchroma" to false,
				"tagalpha" to 255,
				"pingcolor" to Color.WHITE,
				"pingchroma" to false,
				"pingalpha" to 255,
			)

		private fun createSettingsSections(): ArrayList<SettingsSection> =
			arrayListOf(
				SettingsGroup(8.0, ChoiceSettingControl("Mode", 20.0, "mode", "Ping: 16", "16 ms")),
				SettingsGroup(
					8.0,
					ColorSettingControl(
						"Background Color",
						"backgroundcolor",
						"backgroundalpha",
						"backgroundchroma",
					),
					SliderSettingControl("Background Radius", "backgroundradius", 0.0, 16.0),
					ColorSettingControl("FPS Tag Color", "tagcolor", "tagalpha", "tagchroma"),
					ColorSettingControl("FPS Color", "pingcolor", "pingalpha", "pingchroma"),
				),
			)
	}
}
