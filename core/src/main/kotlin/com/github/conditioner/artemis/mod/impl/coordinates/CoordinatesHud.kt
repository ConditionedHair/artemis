package com.github.conditioner.artemis.mod.impl.coordinates

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.game.TickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.ConditionalSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color
import java.util.Locale

open class CoordinatesHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor by Companion {
	private var sample = PositionSample()

	init {
		EventManager.register(this, this::updateCoords)
	}

	private val entries get() = (if (showPreview) PositionSample.PREVIEW else sample).entries(settings)
	private val horizontal get() = settings.getInt("displayMode") == 1
	private val aligned get() = !horizontal && settings.getBoolean("showDirection") && settings.getBoolean("alignDirection")
	private fun textWidth(text: String) = ArtemisClient.platform.font.getStringWidth(text).toDouble()

	override fun buildContent(group: ElementGroup) {
		val entries = entries
		if (entries.isEmpty()) return
		HudElements.addBackground(this, group)
		val directionX = entries.maxOf { textWidth(it.main) }
		var x = HudElements.TEXT_PADDING
		for ((index, entry) in entries.withIndex()) {
			val y = HudElements.TEXT_PADDING + if (horizontal) 0.0 else index * (ArtemisClient.platform.font.fontHeight + 2.0)
			val style = if (settings.getBoolean("perAxisColors")) entry.axis.lowercase(Locale.ROOT) else "tag"
			val parts = mutableListOf(
				HudElements.text(settings, "tag", entry.label, 0.0, 0.0, style),
				HudElements.text(settings, "gps", entry.value, 0.0, 0.0, "gps"),
			)
			if (!aligned) parts.add(HudElements.text(settings, "direction", entry.direction, 0.0, 0.0, "gps"))
			group.addChild(MultiTextElement("row$index", x, y, 1.0, 1.0, Color.WHITE, *parts.toTypedArray()))
			if (aligned && entry.direction.isNotEmpty()) {
				group.addChild(MultiTextElement("direction$index", x + directionX, y, 1.0, 1.0, Color.WHITE,
					HudElements.text(settings, "direction", entry.direction, 0.0, 0.0, "gps")))
			}
			if (horizontal) {
				x += textWidth(entry.text)
				if (index < entries.lastIndex) {
					group.addChild(MultiTextElement("separator$index", x, y, 1.0, 1.0, Color.WHITE,
						HudElements.text(settings, "separator", ", ", 0.0, 0.0, "gps")))
					x += textWidth(", ")
				}
			}
		}
	}

	override val width: Double
		get() {
			val entries = entries
			if (entries.isEmpty()) return 0.0
			val contentWidth = when {
				horizontal -> textWidth(entries.joinToString(", ") { it.text })
				aligned -> entries.maxOf { textWidth(it.main) } + entries.maxOf { textWidth(it.direction) }
				else -> entries.maxOf { textWidth(it.text) }
			}
			return contentWidth + HudElements.TEXT_PADDING * 2
		}

	override val height: Double
		get() = entries.size.let { if (it == 0) 0.0 else HudElements.textHeight(if (horizontal) 1 else it) }

	open fun updateCoords(event: TickEvent) {
		sample = ArtemisClient.platform.observations.position ?: PositionSample()
	}



	companion object : ModDescriptor {
		override val displayName = "Coordinates"
		override val id = "Coordinates"
		override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
		private val axisColors = linkedMapOf("X" to Color(255, 85, 85), "Y" to Color(85, 255, 85), "Z" to Color(85, 85, 255), "Yaw" to Color.WHITE, "Pitch" to Color.WHITE)
		private val defaultSettings = createDefaultSettings()
		private val defaultSettingsSections = createSettingsSections()

		private fun createDefaultSettings(): Map<String, Any> = buildMap {
			put("displayMode", 0)
			put("dimensionMode", 2)
			put("showAxis", true)
			put("showDirection", false)
			put("alignDirection", true)
			put("showX", true)
			put("showY", true)
			put("showZ", true)
			put("showYaw", false)
			put("showPitch", false)
			put("decimalPlaces", 0)
			put("perAxisColors", false)
			put("backgroundColor", Color.BLACK)
			put("backgroundChroma", false)
			put("backgroundAlpha", 128)
			put("tagColor", Color.WHITE)
			put("tagChroma", false)
			put("tagAlpha", 255)
			put("gpsColor", Color.WHITE)
			put("gpsChroma", false)
			put("gpsAlpha", 255)
			for ((axis, color) in axisColors) {
				val key = axis.lowercase(Locale.ROOT)
				put("${key}Color", color)
				put("${key}Alpha", 255)
				put("${key}Chroma", false)
			}
		}

		private fun createSettingsSections(): List<SettingsSection> = listOf(
			SettingsGroup(
				8.0,
				ChoiceSettingControl("Layout", 20.0, "displayMode", "Vertical", "Horizontal"),
				ChoiceSettingControl("Dimension", 20.0, "dimensionMode", "Overworld", "Nether", "Current"),
				ChoiceSettingControl("Decimal Places", 20.0, "decimalPlaces", "0", "1", "2", "3"),
				BooleanSettingControl("Show Axis Labels", "showAxis"),
				BooleanSettingControl("Show Direction", "showDirection"),
				ConditionalSettingControl(BooleanSettingControl("Align Direction (Vertical)", "alignDirection"), "showDirection", true),
				BooleanSettingControl("Show X", "showX"),
				BooleanSettingControl("Show Y", "showY"),
				BooleanSettingControl("Show Z", "showZ"),
				BooleanSettingControl("Show Yaw", "showYaw"),
				BooleanSettingControl("Show Pitch", "showPitch"),
			),
			SettingsGroup(
				8.0,
				ColorSettingControl("Background Color", "backgroundColor", "backgroundAlpha", "backgroundChroma"),
				SliderSettingControl("Background Radius", "backgroundRadius", 0.0, 16.0),
				ColorSettingControl("Coordinates Label Color", "tagColor", "tagAlpha", "tagChroma"),
				ColorSettingControl("Coordinates Color", "gpsColor", "gpsAlpha", "gpsChroma"),
				BooleanSettingControl("Per-Axis Label Colors", "perAxisColors"),
				*axisColors.keys.map { axis ->
					val key = axis.lowercase(Locale.ROOT)
					ConditionalSettingControl(ColorSettingControl("$axis Label Color", key + "Color", key + "Alpha", key + "Chroma"), "perAxisColors", true)
				}.toTypedArray(),
			),
		)
	}
}
