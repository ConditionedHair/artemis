package com.github.conditioner.artemis.ui.chrome

import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color

/** Client chrome for screens whose controls and navigation remain native. */
object ScreenBackground {
	fun draw(renderer: GuiRenderer, width: Int, height: Int) {
		renderer.drawGradientRectangle(0.0, 0.0, width.toDouble(), height.toDouble(), Color(29, 30, 34), Theme.background)
		renderer.drawRectangle(0.0, 0.0, width.toDouble(), 1.0, Theme.accent)
	}
}
