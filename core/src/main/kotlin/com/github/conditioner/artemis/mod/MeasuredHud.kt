package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.ui.render.Canvas

class HudLayout(val width: Double, val height: Double, val draw: Canvas.() -> Unit) {
	companion object {
		val EMPTY = HudLayout(0.0, 0.0) {}
	}
}

abstract class MeasuredHud(
	defaultPosition: () -> ScreenPosition = {
		ScreenPosition(0.0, 0.0, ScreenPosition.Anchor.TOP_LEFT)
	}
) : HudMod(defaultPosition) {
	private var held: HudLayout? = null

	private val layout: HudLayout
		get() = held ?: measure()

	protected abstract fun measure(): HudLayout

	final override val width: Double
		get() = layout.width

	final override val height: Double
		get() = layout.height

	final override fun Canvas.render() = layout.draw(this)

	final override fun <T> withLayout(action: () -> T): T {
		val previous = held
		held = previous ?: measure()
		try {
			return action()
		} finally {
			held = previous
		}
	}
}
