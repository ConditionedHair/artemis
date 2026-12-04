package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.ui.render.GuiRenderer

/** Small static counterpart to the splash emblem. */
class LunarMark : Element() {
	override fun intrinsicSize(renderer: GuiRenderer) = 16.0 to 16.0

	override fun draw(renderer: GuiRenderer) {
		val size = minOf(right - left, bottom - top)
		val cx = left + size / 2
		val cy = top + size / 2
		renderer.drawHollowArc(cx, cy, size * .46, 0, 360, size * .04, Theme.border)
		renderer.drawHollowArc(cx, cy, size * .46, 190, 285, size * .055, Theme.accent)
		renderer.drawArc(cx, cy, size * .26, 0, 360, Theme.text)
		renderer.drawArc(cx + size * .12, cy - size * .08, size * .25, 0, 360, Theme.background)
	}
}
