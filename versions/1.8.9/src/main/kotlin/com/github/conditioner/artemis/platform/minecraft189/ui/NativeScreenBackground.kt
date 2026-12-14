package com.github.conditioner.artemis.platform.minecraft189.ui

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Renderer
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color

/** Native settings remain native screens, with chrome that belongs to the client. */
object NativeScreenBackground {
	private val renderer by lazy(LazyThreadSafetyMode.NONE) { Minecraft189Renderer() }

	@JvmStatic
	fun draw(width: Int, height: Int) {
		renderer.drawGradientRectangle(0.0, 0.0, width.toDouble(), height.toDouble(), Color(29, 30, 34), Theme.background)
		renderer.drawRectangle(0.0, 0.0, width.toDouble(), 1.0, Theme.accent)
	}
}
