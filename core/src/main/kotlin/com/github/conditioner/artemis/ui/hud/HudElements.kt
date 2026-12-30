package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.client.ArtemisClient
import java.awt.Color

object HudElements {
	const val PADDING_X = 5.5
	const val PADDING_Y = 3.5
	const val LINE_GAP = 2.5
	const val PLATE_RADIUS = 0.8
	const val PLATE_ALPHA = 184
	val PLATE = Color(0x080809)

	fun textWidth(text: String): Double =
		ArtemisClient.platform.font.stringWidth(text) + PADDING_X * 2

	fun textHeight(lines: Int = 1): Double =
		ArtemisClient.platform.font.fontHeight * lines + (lines - 1) * LINE_GAP + PADDING_Y * 2
}
