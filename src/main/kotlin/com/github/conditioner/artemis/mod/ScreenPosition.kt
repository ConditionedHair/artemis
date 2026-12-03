package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.game.DisplayAccess

/** Mutable screen fractions and an attachment anchor; positions are not clamped. */
class ScreenPosition(
    var x: Double,
    var y: Double,
    anchor: Anchor?,
) {
    var anchor: Anchor? = anchor
        private set

    fun getAbsoluteX(mod: HudMod): Double =
        x * DisplayAccess.scaledWidth -
            anchor!!.xOffset * mod.realWidth * mod.settings.getDouble("scale")

    fun getAbsoluteY(mod: HudMod): Double =
        y * DisplayAccess.scaledHeight -
            anchor!!.yOffset * mod.realHeight * mod.settings.getDouble("scale")

    /** Moves by scaled-screen deltas; screen dimensions must be nonzero. */
    fun adjust(deltaX: Double, deltaY: Double): ScreenPosition {
        x += deltaX / DisplayAccess.scaledWidth
        y += deltaY / DisplayAccess.scaledHeight
        return this
    }

    /** Changes attachment while preserving the absolute top-left corner. */
    fun updateAnchor(anchor: Anchor, mod: HudMod): ScreenPosition {
        val scale = mod.settings.getDouble("scale")
        x +=
            (anchor.xOffset - this.anchor!!.xOffset) * mod.realWidth * scale /
                DisplayAccess.scaledWidth
        y +=
            (anchor.yOffset - this.anchor!!.yOffset) * mod.realHeight * scale /
                DisplayAccess.scaledHeight
        this.anchor = anchor
        return this
    }

    /** Fraction of the mod's dimensions subtracted from its attachment point. */
    enum class Anchor(val xOffset: Double, val yOffset: Double) {
        TOP_LEFT(0.0, 0.0),
        LEFT_CENTER(0.0, 0.5),
        BOTTOM_LEFT(0.0, 1.0),
        TOP_CENTER(0.5, 0.0),
        CENTER(0.5, 0.5),
        BOTTOM_CENTER(0.5, 1.0),
        TOP_RIGHT(1.0, 0.0),
        RIGHT_CENTER(1.0, 0.5),
        BOTTOM_RIGHT(1.0, 1.0);

        companion object {
            fun getAnchor(xOffset: Double, yOffset: Double): Anchor? = entries.firstOrNull {
                it.xOffset == xOffset && it.yOffset == yOffset
            }
        }
    }
}
