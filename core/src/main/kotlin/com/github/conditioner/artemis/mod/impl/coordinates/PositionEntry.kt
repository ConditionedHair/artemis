package com.github.conditioner.artemis.mod.impl.coordinates

import com.github.conditioner.artemis.platform.PositionSample
import java.util.Locale
import kotlin.math.roundToInt

data class PositionEntry(val axis: String, val label: String, val value: String, val direction: String) {
	val main: String get() = label + value
	val text: String get() = main + direction
}

internal fun PositionSample.entries(hud: CoordinatesHud): List<PositionEntry> {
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
		if (hud.showAxis.value) "$axis " else "",
		format(value, hud.decimalPlaces.value.coerceIn(0, 3)),
		if (hud.showDirection.value && direction.isNotEmpty()) "  ($direction)" else "",
	)
	return buildList {
		if (hud.showX.value) add(entry("X", x * scale, xDirection))
		if (hud.showY.value) add(entry("Y", y))
		if (hud.showZ.value) add(entry("Z", z * scale, zDirection))
		if (hud.showFacing.value) add(PositionEntry("Facing", facing(wrappedYaw), "", ""))
		if (hud.showYaw.value) add(entry("Yaw", wrappedYaw))
		if (hud.showPitch.value) add(entry("Pitch", pitch))
	}
}

private fun facing(yaw: Double): String =
	when {
		yaw >= -45.0 && yaw < 45.0 -> "South"
		yaw >= 45.0 && yaw < 135.0 -> "West"
		yaw >= -135.0 && yaw < -45.0 -> "East"
		else -> "North"
	}

private fun format(value: Double, decimals: Int): String =
	if (decimals == 0) value.roundToInt().toString()
	else String.format(Locale.ROOT, "%.${decimals}f", value)
