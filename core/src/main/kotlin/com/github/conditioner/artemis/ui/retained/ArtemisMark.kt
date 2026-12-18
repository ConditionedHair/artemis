package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.MoonshotMark

abstract class LogoElement : Element() {
	private var startedAt: Long? = null

	protected val elapsedMillis: Double
		get() = startedAt?.let { (Motion.now() - it) / 1_000_000.0 } ?: MoonshotMark.SETTLED

	fun replay() {
		startedAt = Motion.now()
	}
}

class ArtemisMark(var size: Double = 16.0, var timeScale: Double = 1.0) : LogoElement() {
	override fun intrinsicSize(renderer: GuiRenderer) = size to size

	override fun draw(renderer: GuiRenderer) {
		val side = minOf(right - left, bottom - top)
		MoonshotMark.draw(renderer, left, top, side, elapsedMillis, timeScale)
	}
}

class Wordmark(var scale: Double = 1.0) : LogoElement() {
	var color = Theme.text

	override fun intrinsicSize(renderer: GuiRenderer) =
		renderer.getStringWidth("artemis") * scale + 1.0 to renderer.fontHeight * scale

	override fun draw(renderer: GuiRenderer) {
		MoonshotMark.drawWordmark(renderer, left, top, scale * worldScaleX, elapsedMillis, color)
	}
}
