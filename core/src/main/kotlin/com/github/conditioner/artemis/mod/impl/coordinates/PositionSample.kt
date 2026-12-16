package com.github.conditioner.artemis.mod.impl.coordinates

import java.util.Locale
import kotlin.math.roundToInt

/** A single tick's player coordinates and camera orientation, independent of the game classes. */
data class PositionSample(
	val x: Double = 0.0,
	val y: Double = 0.0,
	val z: Double = 0.0,
	val yaw: Double = 0.0,
	val pitch: Double = 0.0,
	val dimension: Int = 0,
) {
	internal fun entries(hud: CoordinatesHud): List<PositionEntry> {
		val scale = when {
			hud.dimension.value == CoordinatesHud.Dimension.OVERWORLD && dimension == -1 -> 8.0
			hud.dimension.value == CoordinatesHud.Dimension.NETHER && dimension == 0 -> 0.125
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
			if (hud.showAxis.value) "$axis: " else "",
			format(value, hud.decimalPlaces.value.coerceIn(0, 3)),
			if (hud.showDirection.value && direction.isNotEmpty()) "  ($direction)" else "",
		)
		return buildList {
			if (hud.showX.value) add(entry("X", x * scale, xDirection))
			if (hud.showY.value) add(entry("Y", y))
			if (hud.showZ.value) add(entry("Z", z * scale, zDirection))
			if (hud.showYaw.value) add(entry("Yaw", wrappedYaw))
			if (hud.showPitch.value) add(entry("Pitch", pitch))
		}
	}

	private fun format(value: Double, decimals: Int): String =
		if (decimals == 0) value.roundToInt().toString()
		else String.format(Locale.ROOT, "%.${decimals}f", value)

	companion object {
		val PREVIEW = PositionSample(128.5, 64.0, -256.5, -135.0, 12.5)
	}
}

data class PositionEntry(val axis: String, val label: String, val value: String, val direction: String) {
	val main: String get() = label + value
	val text: String get() = main + direction
}
