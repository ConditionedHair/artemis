package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.ui.retained.Box
import com.github.conditioner.artemis.ui.retained.Button
import com.github.conditioner.artemis.ui.retained.Scroll
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color

/** Shared retained menu frame. Animation transforms drawing and hit-testing together. */
abstract class MenuScreen(private val skipAnimation: Boolean) : RetainedScreen() {
    protected val panel =
        Box().apply {
            width = PANEL_WIDTH
            height = PANEL_HEIGHT
            background = Theme.background
        }
    protected val content =
        Scroll().apply {
            x = 14.0
            y = 52.0
            width = PANEL_WIDTH - 34.0
            height = PANEL_HEIGHT - 76.0
        }
    private var openedAt = 0L
    protected abstract val title: String
    protected open val subtitle = "Configure your experience"
    protected open val closeLabel = "Close"

    protected open fun closeMenu() = ScreenController.close(this)

    final override fun buildContent() {
        openedAt = System.currentTimeMillis()
        root.background = Color(0, 0, 0, 180)
        root.add(panel)
        panel.add(
            Text(title).apply {
                x = 14.0
                y = 12.0
                scale = minOf(1.2, 280.0 / maxOf(1, ScreenController.renderer.getStringWidth(text)))
            }
        )
        panel.add(
            Text(subtitle).apply {
                x = 14.0
                y = 30.0
                color = Theme.muted
                scale = 0.75
            }
        )
        panel.add(
            Button(closeLabel) { closeMenu() }
                .apply {
                    x = PANEL_WIDTH - 62.0
                    y = 12.0
                    width = 48.0
                    height = 22.0
                }
        )
        panel.add(
            Box().apply {
                x = 14.0
                y = 44.0
                width = PANEL_WIDTH - 28.0
                height = 1.0
                background = Theme.surface
            }
        )
        panel.add(
            Text("Changes apply immediately").apply {
                x = 14.0
                y = PANEL_HEIGHT - 14.0
                scale = 0.65
                color = Theme.muted
            }
        )
        buildMenu()
        panel.add(content)
    }

    protected abstract fun buildMenu()

    final override fun updateContent(width: Double, height: Double) {
        val progress =
            if (skipAnimation) 1.0
            else ((System.currentTimeMillis() - openedAt) / 150.0).coerceIn(0.001, 1.0)
        val fit =
            minOf(
                    1.0,
                    (width - 16.0) / PANEL_WIDTH,
                    (height - 16.0) / PANEL_HEIGHT,
                    width * 0.78 / PANEL_WIDTH,
                    height * 0.80 / PANEL_HEIGHT,
                )
                .coerceAtLeast(0.001)
        val scale = fit * progress
        panel.scaleX = scale
        panel.scaleY = scale
        panel.x = (width - PANEL_WIDTH * scale) / 2.0
        panel.y = (height - PANEL_HEIGHT * scale) / 2.0
    }

    companion object {
        const val PANEL_WIDTH = 420.0
        const val PANEL_HEIGHT = 280.0
    }
}
