package com.github.conditioner.artemis.ui.render

import java.awt.Color

/** GUI-space drawing seam; version adapters own game objects, font access and GL state. */
abstract class GuiRenderer {
    abstract fun drawString(
        text: String,
        x: Double,
        y: Double,
        scaleX: Double,
        scaleY: Double,
        color: Color,
    )

    abstract fun getStringWidth(text: String): Int

    abstract val fontHeight: Int

    /** Replaces the current clip, without maintaining a nested clip stack. */
    abstract fun enableScissor(x: Double, y: Double, width: Double, height: Double)

    abstract fun disableScissor()

    abstract fun drawRectangle(x: Double, y: Double, width: Double, height: Double, color: Color)

    abstract fun drawGradientRectangle(
        x: Double,
        y: Double,
        width: Double,
        height: Double,
        top: Color,
        bottom: Color,
    )

    abstract fun drawImage(
        image: Any?,
        x: Double,
        y: Double,
        width: Double,
        height: Double,
        u: Double,
        v: Double,
        regionWidth: Double,
        regionHeight: Double,
        textureWidth: Double,
        textureHeight: Double,
    )

    abstract fun drawItem(item: Any?, x: Double, y: Double, scaleX: Double, scaleY: Double)

    /**
     * Optional vanilla stack count and durability overlays; legacy adapters still draw the icon.
     */
    open fun drawItem(
        item: Any?,
        x: Double,
        y: Double,
        scaleX: Double,
        scaleY: Double,
        decorations: Boolean,
        countOverride: String?,
    ) {
        drawItem(item, x, y, scaleX, scaleY)
    }

    /** A resource-pack hotbar strip, 20 * slots + 2 by 22 pixels, rotated when vertical. */
    open fun drawHotbar(
        x: Double,
        y: Double,
        slots: Int,
        vertical: Boolean,
        scaleX: Double,
        scaleY: Double,
    ) {}

    abstract fun drawArc(x: Double, y: Double, radius: Double, start: Int, end: Int, color: Color)

    abstract fun drawHollowArc(
        x: Double,
        y: Double,
        radius: Double,
        start: Int,
        end: Int,
        thickness: Double,
        color: Color,
    )
}
