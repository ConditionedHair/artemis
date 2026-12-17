package com.github.conditioner.artemis.mod.impl.coordinates

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.mod.settings.Labeled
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

open class CoordinatesHud : HudMod(), ModDescriptor by Companion {
	enum class Layout(override val label: String) : Labeled {
		VERTICAL("Vertical"),
		HORIZONTAL("Horizontal"),
	}

	/** Which dimension's coordinate scale to show. */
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

	/** Label styles used when [perAxisColors] is on, keyed by axis name. */
	val axisStyles: Map<String, ColorStyle> =
		axisColors.mapValuesTo(LinkedHashMap()) { (axis, color) ->
			settings.colorStyle(axis.lowercase(Locale.ROOT), color)
		}

	override val settingsSections: List<SettingsSection> =
		listOf(
			SettingsGroup(
				8.0,
				ChoiceSettingControl("Layout", 20.0, layout),
				ChoiceSettingControl("Dimension", 20.0, dimension),
				ChoiceSettingControl("Decimal Places", 20.0, decimalPlaces),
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
				8.0,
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
		EventManager.register(this, this::updateCoords)
	}

	private val entries get() = (if (showPreview) PositionSample.PREVIEW else sample).entries(this)
	private val horizontal get() = layout.value == Layout.HORIZONTAL
	private val aligned get() = !horizontal && showDirection.value && alignDirection.value
	private fun textWidth(text: String) = ArtemisClient.platform.font.getStringWidth(text).toDouble()

	override fun buildContent(group: ElementGroup) {
		val entries = entries
		if (entries.isEmpty()) return
		HudElements.addBackground(this, group)
		val directionX = entries.maxOf { textWidth(it.main) }
		var x = HudElements.TEXT_PADDING
		for ((index, entry) in entries.withIndex()) {
			val y = HudElements.TEXT_PADDING + if (horizontal) 0.0 else index * (ArtemisClient.platform.font.fontHeight + 2.0)
			val label = if (perAxisColors.value) axisStyles.getValue(entry.axis) else tag
			val parts = mutableListOf(
				HudElements.text(label, "tag", entry.label, 0.0, 0.0),
				HudElements.text(gps, "gps", entry.value, 0.0, 0.0),
			)
			if (!aligned) parts.add(HudElements.text(gps, "direction", entry.direction, 0.0, 0.0))
			group.addChild(MultiTextElement("row$index", x, y, 1.0, 1.0, Color.WHITE, *parts.toTypedArray()))
			if (aligned && entry.direction.isNotEmpty()) {
				group.addChild(MultiTextElement("direction$index", x + directionX, y, 1.0, 1.0, Color.WHITE,
					HudElements.text(gps, "direction", entry.direction, 0.0, 0.0)))
			}
			if (horizontal) {
				x += textWidth(entry.text)
				if (index < entries.lastIndex) {
					group.addChild(MultiTextElement("separator$index", x, y, 1.0, 1.0, Color.WHITE,
						HudElements.text(gps, "separator", ", ", 0.0, 0.0)))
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
		override val description get() = "Position, facing and current biome."
		override val id = "Coordinates"
		override val supportedVersions get() = arrayOf("1.8.9", "1.21.10")
		private val axisColors = linkedMapOf("X" to Color(255, 85, 85), "Y" to Color(85, 255, 85), "Z" to Color(85, 85, 255), "Yaw" to Color.WHITE, "Pitch" to Color.WHITE)
	}
}
