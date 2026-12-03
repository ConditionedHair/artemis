package com.github.conditioner.artemis.ui.element

import com.github.conditioner.artemis.ui.render.RenderAdjustment
import com.github.conditioner.artemis.ui.screen.Screen
import com.github.conditioner.artemis.util.ColorMath
import java.awt.Color

/** Local coordinates and colour compose with the parent's scaled coordinate space. */
abstract class DrawableElement(
    val localName: String,
    x: Double,
    y: Double,
    xScale: Double,
    yScale: Double,
    color: Color,
) : UiElement() {
    protected var screen: Screen? = null
    open var name: String? = null
        protected set

    /** Changes ancestry only, without rebuilding names or group membership. */
    open var parent: ElementGroup? = null
    internal var isUpdated: Boolean = false
        private set

    open var localX: Double = x
    open var localY: Double = y
    open var localScaleX: Double = xScale
    open var localScaleY: Double = yScale
    open var localColor: Color = color

    open val left: Double
        get() = parent?.let { it.left + localX * it.xScale } ?: localX

    open val right: Double
        get() = left + width

    open val top: Double
        get() = parent?.let { it.top + localY * it.yScale } ?: localY

    open val bottom: Double
        get() = top + height

    open val xScale: Double
        get() = parent?.let { it.xScale * localScaleX } ?: localScaleX

    open val yScale: Double
        get() = parent?.let { it.yScale * localScaleY } ?: localScaleY

    open val color: Color
        get() = parent?.let { ColorMath.multiply(it.color, localColor) } ?: localColor

    abstract val width: Double

    abstract val height: Double

    /** Applied adjustments are restored in their original order, including when drawing fails. */
    fun render(vararg adjustments: RenderAdjustment) {
        for (adjustment in adjustments) adjustment.apply()
        try {
            render(left, top, xScale, yScale, color)
        } finally {
            for (adjustment in adjustments) adjustment.restore()
        }
    }

    abstract fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color)

    /** A null parent uses screen coordinates; a null screen permits detached layouts. */
    open fun update(screen: Screen?, parent: ElementGroup?, parentName: String?) {
        this.screen = screen
        this.parent = parent
        name = "$parentName.$localName"
        isUpdated = true
    }

    /** Bounds exclude their edges. */
    open fun isHovered(mouseX: Double, mouseY: Double): Boolean =
        mouseX > left && mouseX < right && mouseY > top && mouseY < bottom

    open fun setLocalScale(xScale: Double, yScale: Double) {
        localScaleX = xScale
        localScaleY = yScale
    }
}
