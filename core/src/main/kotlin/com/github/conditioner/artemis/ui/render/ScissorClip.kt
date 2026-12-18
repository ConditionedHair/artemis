package com.github.conditioner.artemis.ui.render

import com.github.conditioner.artemis.ui.screen.ScreenController

open class ScissorClip(
	private val x: Double,
	private val y: Double,
	private val width: Double,
	private val height: Double,
) : RenderAdjustment() {
	override fun apply() {
		ScreenController.renderer.enableScissor(x, y, width, height)
	}

	override fun restore() {
		ScreenController.renderer.disableScissor()
	}
}
