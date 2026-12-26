package com.github.conditioner.artemis.ui.component.impl

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.Size
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.MoonshotMark
import com.github.conditioner.artemis.ui.style.ComponentStyles

abstract class Logo : Component<ComponentStyles>() {
	private var startedAt: Long? = null

	protected val elapsedMillis: Double
		get() = startedAt?.let { (Motion.now() - it) / 1_000_000.0 } ?: MoonshotMark.SETTLED

	fun replay() {
		startedAt = Motion.now()
	}
}

class ArtemisMark(private val size: Double = 16.0, private val timeScale: Double = 1.0) : Logo() {
	override fun intrinsicSize(renderer: GuiRenderer) = Size(size, size)

	override fun render(renderer: GuiRenderer) {
		val side = minOf(right - left, bottom - top)
		MoonshotMark.draw(renderer, left, top, side, elapsedMillis, timeScale)
	}
}

class Wordmark : Logo() {
	override fun intrinsicSize(renderer: GuiRenderer) = Size(renderer.stringWidth("artemis") * styles.fontSize + 1.0, renderer.fontHeight * styles.fontSize)

	override fun render(renderer: GuiRenderer) {
		MoonshotMark.drawWordmark(renderer, left, top, styles.fontSize * worldScale, elapsedMillis, styles.color)
	}
}
