package com.github.conditioner.artemis.ui.render

/** Settled Moonshot mark for callers that only need a static logo. */
object ArtemisBrand {
	fun draw(renderer: GuiRenderer, x: Double, y: Double, size: Double) {
		MoonshotMark.draw(renderer, x, y, size)
	}
}
