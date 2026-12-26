package com.github.conditioner.artemis.ui.hud

import com.github.conditioner.artemis.client.ArtemisClient

object HudElements {
	const val TEXT_PADDING = 4.0

	fun textWidth(text: String): Double =
		ArtemisClient.platform.font.stringWidth(text) + TEXT_PADDING * 2

	fun textHeight(lines: Int = 1): Double =
		ArtemisClient.platform.font.fontHeight * lines + (lines - 1) * 2.0 + TEXT_PADDING * 2
}
