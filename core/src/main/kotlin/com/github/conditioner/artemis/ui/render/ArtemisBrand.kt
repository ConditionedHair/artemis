package com.github.conditioner.artemis.ui.render

import com.github.conditioner.artemis.resource.ImageResources

/** Shared untinted bow artwork; small chrome uses optically heavier strokes. */
object ArtemisBrand {
	const val RESOURCE = "artemis-mark.png"
	const val SMALL_RESOURCE = "artemis-mark-small.png"

	fun draw(renderer: GuiRenderer, x: Double, y: Double, size: Double) {
		if (size <= 0.0) return
		val small = size < 32.0
		val pixels = if (small) 96.0 else 720.0
		renderer.drawImage(
			ImageResources.getResource(if (small) SMALL_RESOURCE else RESOURCE),
			x, y, size, size, 0.0, 0.0, pixels, pixels, pixels, pixels,
		)
	}
}
