package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.game.DisplayAccess
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.RoundedRectangleElement
import java.awt.Color

/** Shared centred panel and opening animation for catalog and module settings screens. */
abstract class AnimatedPanelScreen(skipAnimation: Boolean) : Screen(true) {
    private val openedAt = if (skipAnimation) 0L else System.currentTimeMillis()

    final override fun renderScreen() {
        val screenWidth = DisplayAccess.scaledWidth
        val screenHeight = DisplayAccess.scaledHeight
        val animationScale =
            Math.min(
                (System.currentTimeMillis() - openedAt) / ANIMATION_DURATION_MILLIS,
                1.0,
            )
        val panel = createPanel(screenWidth, screenHeight, animationScale)
        renderScreen(panel, screenWidth, screenHeight, animationScale)
        postRender()
    }

    private fun createPanel(
        screenWidth: Double,
        screenHeight: Double,
        scale: Double,
    ): ElementGroup {
        val panel =
            ElementGroup(
                "everything",
                screenWidth / 2.0 - scale * PANEL_WIDTH / 2.0,
                screenHeight / 2.0 - scale * 100.0,
                scale,
                scale,
                Color.WHITE,
            )
        panel.addChildren(
            RoundedRectangleElement(
                "background",
                0.0,
                0.0,
                PANEL_WIDTH,
                PANEL_HEIGHT,
                5.0,
                Color(40, 40, 40),
            ),
            RoundedRectangleElement(
                "background2",
                1.0,
                1.0,
                PANEL_WIDTH - 2.0,
                PANEL_HEIGHT - 2.0,
                4.0,
                Color(60, 60, 60),
            ),
        )
        return panel
    }

    abstract fun renderScreen(
        panel: ElementGroup,
        screenWidth: Double,
        screenHeight: Double,
        animationScale: Double,
    )

    abstract fun postRender()

    companion object {
        private const val PANEL_WIDTH = 260.0
        private const val PANEL_HEIGHT = 155.0
        private const val ANIMATION_DURATION_MILLIS = 150.0
    }
}
