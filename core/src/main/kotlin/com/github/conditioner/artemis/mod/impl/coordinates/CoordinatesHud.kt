package com.github.conditioner.artemis.mod.impl.coordinates

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.HudLayout
import com.github.conditioner.artemis.mod.MeasuredHud
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.mod.settings.Labeled
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.platform.PositionSample
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.ConditionalSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color
import java.util.Locale

class CoordinatesHud : MeasuredHud(), ModDescriptor by Companion {
	enum class Layout(override val label: String) : Labeled {
		VERTICAL("Vertical"),
		HORIZONTAL("Horizontal"),
	}

	enum class Dimension(override val label: String) : Labeled {
		OVERWORLD("Overworld"),
		NETHER("Nether"),
		CURRENT("Current"),
	}

	val layout = settings.choice("displayMode", Layout.VERTICAL)
	val dimension = settings.choice("dimensionMode", Dimension.CURRENT)
	val decimalPlaces = settings.choice("decimalPlaces", 0, "0", "1", "2", "3")
	val showAxis = settings.boolean("showAxis", true)
	val showDirection = settings.boolean("showDirection", false)
	val alignDirection = settings.boolean("alignDirection", true)
	val showX = settings.boolean("showX", true)
	val showY = settings.boolean("showY", true)
	val showZ = settings.boolean("showZ", true)
	val showYaw = settings.boolean("showYaw", false)
	val showPitch = settings.boolean("showPitch", false)
	val perAxisColors = settings.boolean("perAxisColors", false)
	val tag = settings.colorStyle("tag", Color.WHITE)
	val gps = settings.colorStyle("gps", Color.WHITE)

	val axisStyles: Map<String, ColorStyle> =
		axisColors.mapValuesTo(LinkedHashMap()) { (axis, color) ->
			settings.colorStyle(axis.lowercase(Locale.ROOT), color)
		}

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(
				ChoiceSettingControl("Layout", layout),
				ChoiceSettingControl("Dimension", dimension),
				ChoiceSettingControl("Decimal Places", decimalPlaces),
				BooleanSettingControl("Show Axis Labels", showAxis),
				BooleanSettingControl("Show Direction", showDirection),
				ConditionalSettingControl(
					BooleanSettingControl("Align Direction (Vertical)", alignDirection)
				) {
					showDirection.value
				},
				BooleanSettingControl("Show X", showX),
				BooleanSettingControl("Show Y", showY),
				BooleanSettingControl("Show Z", showZ),
				BooleanSettingControl("Show Yaw", showYaw),
				BooleanSettingControl("Show Pitch", showPitch),
			),
			SettingsGroup(
				ColorSettingControl("Background Color", background),
				SliderSettingControl("Background Radius", backgroundRadius, 0.0, 16.0),
				ColorSettingControl("Coordinates Label Color", tag),
				ColorSettingControl("Coordinates Color", gps),
				BooleanSettingControl("Per-Axis Label Colors", perAxisColors),
				*axisStyles
					.map { (axis, style) ->
						ConditionalSettingControl(ColorSettingControl("$axis Label Color", style)) {
							perAxisColors.value
						}
					}
					.toTypedArray(),
			),
		)

	private var sample = PositionSample()

	init {
		EventManager.register(this::updateCoords)
	}

	override fun measure(): HudLayout {
		val entries = (if (showPreview) PositionSample.PREVIEW else sample).entries(this)
		if (entries.isEmpty()) return HudLayout.EMPTY
		return if (layout.value == Layout.HORIZONTAL) row(entries) else column(entries)
	}

	private fun measureText(text: String) = ArtemisClient.platform.font.stringWidth(text).toDouble()

	private fun row(entries: List<PositionEntry>): HudLayout {
		val width = measureText(entries.joinToString(", ") { it.text }) + HudElements.TEXT_PADDING * 2
		return HudLayout(width, HudElements.textHeight()) {
			drawBackground()
			val y = HudElements.TEXT_PADDING
			var x = HudElements.TEXT_PADDING
			for ((index, entry) in entries.withIndex()) {
				text(entry.direction, drawLabelled(entry, x, y), y, gps)
				x += measureText(entry.text)
				if (index < entries.lastIndex) x = text(", ", x, y, gps)
			}
		}
	}

	private fun column(entries: List<PositionEntry>): HudLayout {
		val aligned = showDirection.value && alignDirection.value
		val directionX = entries.maxOf { measureText(it.main) }
		val contentWidth =
			if (aligned) directionX + entries.maxOf { measureText(it.direction) } else entries.maxOf { measureText(it.text) }
		return HudLayout(contentWidth + HudElements.TEXT_PADDING * 2, HudElements.textHeight(entries.size)) {
			drawBackground()
			val x = HudElements.TEXT_PADDING
			for ((index, entry) in entries.withIndex()) {
				val y = HudElements.TEXT_PADDING + index * (textHeight + 2.0)
				val end = drawLabelled(entry, x, y)
				text(entry.direction, if (aligned) x + directionX else end, y, gps)
			}
		}
	}

	private fun Canvas.drawLabelled(entry: PositionEntry, x: Double, y: Double): Double {
		val label = if (perAxisColors.value) axisStyles.getValue(entry.axis) else tag
		return text(entry.value, text(entry.label, x, y, label), y, gps)
	}

	fun updateCoords(event: TickEvent) {
		sample = ArtemisClient.platform.observations.position ?: PositionSample()
	}

	companion object : ModDescriptor {
		override val id = "Coordinates"
		override val displayName = "Coordinates"
		override val description = "Position, facing and current biome."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		private val axisColors = linkedMapOf("X" to Color(255, 85, 85), "Y" to Color(85, 255, 85), "Z" to Color(85, 85, 255), "Yaw" to Color.WHITE, "Pitch" to Color.WHITE)
	}
}
