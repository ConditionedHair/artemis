package com.github.conditioner.artemis.mod.impl.coordinates

import com.github.conditioner.artemis.mod.ModSettings
import java.util.Locale
import kotlin.math.roundToInt

/** A single tick's player coordinates and camera orientation, independent of the game classes. */
internal data class PositionSample(
	val x: Double = 0.0,
	val y: Double = 0.0,
	val z: Double = 0.0,
	val yaw: Double = 0.0,
	val pitch: Double = 0.0,
	val dimension: Int = 0,
) {
	fun entries(settings: ModSettings): List<PositionEntry> {
		val scale = when {
			settings.getInt("dimensionMode") == 0 && dimension == -1 -> 8.0
			settings.getInt("dimensionMode") == 1 && dimension == 0 -> 0.125
			else -> 1.0
		}
		val wrappedYaw = ((yaw % 360.0 + 540.0) % 360.0) - 180.0
		val xDirection = when {
			wrappedYaw > -180.0 && wrappedYaw < 0.0 -> "+"
			wrappedYaw > 0.0 && wrappedYaw < 180.0 -> "-"
			else -> ""
		}
		val zDirection = when {
			wrappedYaw > -90.0 && wrappedYaw < 90.0 -> "+"
			wrappedYaw < -90.0 || wrappedYaw > 90.0 -> "-"
			else -> ""
		}
		fun entry(axis: String, value: Double, direction: String = ""): PositionEntry = PositionEntry(
			axis,
			if (settings.getBoolean("showAxis")) "$axis: " else "",
			format(value, settings.getInt("decimalPlaces").coerceIn(0, 3)),
			if (settings.getBoolean("showDirection") && direction.isNotEmpty()) "  ($direction)" else "",
		)
		return buildList {
			if (settings.getBoolean("showX")) add(entry("X", x * scale, xDirection))
			if (settings.getBoolean("showY")) add(entry("Y", y))
			if (settings.getBoolean("showZ")) add(entry("Z", z * scale, zDirection))
			if (settings.getBoolean("showYaw")) add(entry("Yaw", wrappedYaw))
			if (settings.getBoolean("showPitch")) add(entry("Pitch", pitch))
		}
	}

	private fun format(value: Double, decimals: Int): String =
		if (decimals == 0) value.roundToInt().toString()
		else String.format(Locale.ROOT, "%.${decimals}f", value)

	companion object {
		val PREVIEW = PositionSample(128.5, 64.0, -256.5, -135.0, 12.5)
	}
}

internal data class PositionEntry(val axis: String, val label: String, val value: String, val direction: String) {
	val main: String get() = label + value
	val text: String get() = main + direction
}
