package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.ui.render.ArtemisBrand
import com.github.conditioner.artemis.ui.render.GuiRenderer

/** Small static counterpart to the splash emblem. */
class ArtemisMark : Element() {
	override fun intrinsicSize(renderer: GuiRenderer) = 16.0 to 16.0

	override fun draw(renderer: GuiRenderer) {
		val size = minOf(right - left, bottom - top)
		ArtemisBrand.draw(renderer, left, top, size)
	}
}
