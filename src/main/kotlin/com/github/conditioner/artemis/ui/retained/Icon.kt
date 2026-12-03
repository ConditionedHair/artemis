package com.github.conditioner.artemis.ui.retained

import com.github.conditioner.artemis.ui.render.GuiRenderer
import com.github.conditioner.artemis.ui.render.UiIcon

/** Decorative image; the scene bubbles input through it to its owning control. */
class Icon(val icon: UiIcon) : Element() {
    override fun intrinsicSize(renderer: GuiRenderer) = 18.0 to 18.0

    override fun draw(renderer: GuiRenderer) {
        super.draw(renderer)
        icon.draw(renderer, left, top, right - left, bottom - top)
    }
}

/** Separate settings action, with a visible label on hover and keyboard focus. */
class IconButton(val icon: UiIcon, val tooltip: String, onClick: () -> Unit = {}) :
    Button(onClick = onClick) {
    init {
        width = 28.0
        height = 28.0
        padding = 0.0
    }

    override fun draw(renderer: GuiRenderer) {
        super.draw(renderer)
        val size = minOf(16.0, measuredWidth, measuredHeight)
        icon.draw(
            renderer,
            left + (measuredWidth - size) * worldScaleX / 2,
            top + (measuredHeight - size) * worldScaleY / 2,
            size * worldScaleX,
            size * worldScaleY,
        )
        if ((hovered || focused) && tooltip.isNotEmpty()) {
            // Catalogue reserves space between the cog and toggle for this label.
            renderer.drawString(
                tooltip,
                right + 2.0 * worldScaleX,
                top + (measuredHeight - renderer.fontHeight * 0.7) * worldScaleY / 2,
                worldScaleX * 0.7,
                worldScaleY * 0.7,
                Theme.text,
            )
        }
    }
}
