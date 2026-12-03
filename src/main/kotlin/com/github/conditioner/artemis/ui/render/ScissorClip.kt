package com.github.conditioner.artemis.ui.render

import com.github.conditioner.artemis.ui.screen.ScreenController

/** Clips a scaled GUI rectangle without nesting clips. */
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
