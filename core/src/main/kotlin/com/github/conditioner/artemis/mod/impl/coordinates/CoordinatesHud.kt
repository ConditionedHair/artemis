package com.github.conditioner.artemis.mod.impl.coordinates

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.event.impl.TickEvent
import com.github.conditioner.artemis.mod.HudLayout
import com.github.conditioner.artemis.mod.MeasuredHud
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.mod.ScreenPosition
import com.github.conditioner.artemis.mod.settings.ColorStyle
import com.github.conditioner.artemis.mod.settings.Labeled
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.platform.PositionSample
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.theme.colorScheme
import java.awt.Color
import java.util.Locale

class CoordinatesHud : MeasuredHud({ ScreenPosition(ScreenPosition.INSET_X, 0.184, ScreenPosition.Anchor.TOP_LEFT) }), ModDescriptor by Companion {
	enum class Layout(override val label: String) : Labeled {
		VERTICAL("Vertical"),
		HORIZONTAL("Horizontal"),
	}

	enum class Dimension(override val label: String) : Labeled {
		OVERWORLD("Overworld"),
		NETHER("Nether"),
		CURRENT("Current"),
	}

	val layout = settings.choice("displayMode", Layout.VERTICAL, "Layout")
	val dimension = settings.choice("dimensionMode", Dimension.CURRENT, "Dimension")
	val decimalPlaces = settings.choice("decimalPlaces", 0, "Decimal Places", listOf("0", "1", "2", "3"))
	val showAxis = settings.boolean("showAxis", true, "Show Axis Labels")
	val showDirection = settings.boolean("showDirection", false, "Show Direction")
	val alignDirection =
		settings.boolean("alignDirection", true, "Align Direction (Vertical)") { showDirection.value }
	val showX = settings.boolean("showX", true, "Show X")
	val showY = settings.boolean("showY", true, "Show Y")
	val showZ = settings.boolean("showZ", true, "Show Z")
	val showFacing = settings.boolean("showFacing", true, "Show Facing")
	val showYaw = settings.boolean("showYaw", false, "Show Yaw")
	val showPitch = settings.boolean("showPitch", false, "Show Pitch")

	init {
		settings.group()
		settings.show(background, "Background Color")
		settings.show(backgroundRadius, "Background Radius", 0.0..16.0)
	}

	val tag = settings.colorStyle("tag", colorScheme.silver, "Coordinates Label Color")
	val gps = settings.colorStyle("gps", colorScheme.white, "Coordinates Color")
	val perAxisColors = settings.boolean("perAxisColors", false, "Per-Axis Label Colors")

	val axisStyles: Map<String, ColorStyle> =
		axisColors.mapValuesTo(LinkedHashMap()) { (axis, color) ->
			settings.colorStyle(axis.lowercase(Locale.ROOT), color, "$axis Label Color") { perAxisColors.value }
		}

	override val look get() = super.look + perAxisColors

	private var sample = PositionSample()

	init {
		EventManager.register(this::updateCoords)
	}

	override fun measure(): HudLayout {
		val entries = (if (showPreview) PositionSample.PREVIEW else sample).entries(this)
		if (entries.isEmpty()) return HudLayout.EMPTY
		return if (layout.value == Layout.HORIZONTAL) row(entries) else column(entries)
	}

	private fun measureText(text: String) = ArtemisClient.platform.font.stringWidth(text)

	private fun row(entries: List<PositionEntry>): HudLayout {
		val width = measureText(entries.joinToString(", ") { it.text }) + HudElements.PADDING_X * 2
		return HudLayout(width, HudElements.textHeight()) {
			drawBackground()
			val y = HudElements.PADDING_Y
			var x = HudElements.PADDING_X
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
		return HudLayout(contentWidth + HudElements.PADDING_X * 2, HudElements.textHeight(entries.size)) {
			drawBackground()
			val x = HudElements.PADDING_X
			for ((index, entry) in entries.withIndex()) {
				val y = HudElements.PADDING_Y + index * (textHeight + HudElements.LINE_GAP)
				val end = drawLabelled(entry, x, y)
				text(entry.direction, if (aligned) x + directionX else end, y, gps)
			}
		}
	}

	private fun Canvas.drawLabelled(entry: PositionEntry, x: Double, y: Double): Double {
		val label = axisStyles[entry.axis]?.takeIf { perAxisColors.value } ?: tag
		return text(entry.value, text(entry.label, x, y, label), y, gps)
	}

	fun updateCoords(event: TickEvent) {
		sample = ArtemisClient.platform.observations.position ?: PositionSample()
	}

	companion object : ModDescriptor {
		override val id = "Coordinates"
		override val previousIds = listOf("GPSDisplay")
		override val displayName = "Coordinates"
		override val description = "Position, direction and rotation."
		override val supportedVersions = listOf(GameVersion.ONE_EIGHT_NINE, GameVersion.ONE_TWENTY_ONE_TEN)

		private val axisColors = linkedMapOf("X" to Color(255, 85, 85), "Y" to Color(85, 255, 85), "Z" to Color(85, 85, 255), "Yaw" to Color.WHITE, "Pitch" to Color.WHITE)
	}
}
