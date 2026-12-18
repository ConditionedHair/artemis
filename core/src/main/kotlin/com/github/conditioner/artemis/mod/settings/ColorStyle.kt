package com.github.conditioner.artemis.mod.settings

import com.github.conditioner.artemis.ui.hud.HudElements
import java.awt.Color

class ColorStyle internal constructor(
	val prefix: String,
	val color: Setting<Color>,
	val alpha: Setting<Int>,
	val chroma: Setting<Boolean>,
) {
	fun resolve(x: Double = 0.0, y: Double = 0.0): Color =
		if (chroma.value) HudElements.chroma(x, y, alpha.value, CHROMA_CYCLE_MILLIS)
		else HudElements.withAlpha(color.value, alpha.value)

	companion object {
		const val CHROMA_CYCLE_MILLIS = 4000
	}
}
