package com.github.conditioner.artemis.mod.impl.coordinates

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.game.TickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class CoordinatesHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor {
	private var x = 0.0
	private var y = 0.0
	private var z = 0.0

	init {
		EventManager.register(this, this::updateCoords)
	}

	override fun buildContent(group: ElementGroup) {
		val coordinates = ElementGroup("text", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
		coordinates.addChildren(
			coordinateRow("X: ", x, HudElements.TEXT_PADDING),
			coordinateRow("Y: ", y, HudElements.TEXT_PADDING + rowPitch),
			coordinateRow("Z: ", z, HudElements.TEXT_PADDING + rowPitch * 2),
		)
		HudElements.addBackground(this, group)
		group.addChild(coordinates)
	}

	private fun coordinateRow(label: String, coordinate: Double, rowY: Double): MultiTextElement {
		// Preserve the original narrowing through double, including extreme-coordinate behaviour.
		val value = coordinateText(coordinate)
		return MultiTextElement(
			"text",
			HudElements.TEXT_PADDING,
			rowY,
			1.0,
			1.0,
			Color.WHITE,
			HudElements.text(settings, "tag", label, 0.0, 0.0, "tag"),
			HudElements.text(settings, "gps", value, 0.0, 0.0, "gps"),
		)
	}

	private fun coordinateText(value: Double) = Math.round(value).toDouble().toInt().toString()

	private val rowPitch: Double
		get() = ArtemisClient.platform.font.fontHeight + 2.0

	override val width: Double
		get() = listOf("X: " + coordinateText(x), "Y: " + coordinateText(y), "Z: " + coordinateText(z))
			.maxOf { HudElements.textWidth(it) }

	override val height: Double
		get() = HudElements.textHeight(3)

	open fun updateCoords(event: TickEvent) {
		val player = PlayerPositionAccess.clientPlayer
		if (player != null) {
			x = PlayerPositionAccess.getEntityX(player)
			y = PlayerPositionAccess.getEntityY(player)
			z = PlayerPositionAccess.getEntityZ(player)
		}
	}

	override val displayName: String = "GPS"

	override val id: String = "GPSDisplay"

	override val supportedVersions: Array<String>
		get() = arrayOf("1.8.9")

	companion object {
		private val defaultSettings = createDefaultSettings()
		private val defaultSettingsSections = createSettingsSections()

		private fun createDefaultSettings(): HashMap<String, Any> =
			hashMapOf(
				"backgroundColor" to Color(0, 0, 0),
				"backgroundChroma" to false,
				"backgroundAlpha" to 128,
				"tagColor" to Color.WHITE,
				"tagChroma" to false,
				"tagAlpha" to 255,
				"gpsColor" to Color.WHITE,
				"gpsChroma" to false,
				"gpsAlpha" to 255,
			)

		private fun createSettingsSections(): ArrayList<SettingsSection> =
			arrayListOf(
				SettingsGroup(
					8.0,
					ColorSettingControl(
						"Background Color",
						"backgroundColor",
						"backgroundAlpha",
						"backgroundChroma",
					),
					SliderSettingControl("Background Radius", "backgroundRadius", 0.0, 16.0),
					ColorSettingControl("GPS Tag Color", "tagColor", "tagAlpha", "tagChroma"),
					ColorSettingControl("GPS Color", "gpsColor", "gpsAlpha", "gpsChroma"),
				)
			)
	}
}
