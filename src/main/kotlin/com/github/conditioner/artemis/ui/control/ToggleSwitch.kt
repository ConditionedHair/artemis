package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.util.ListOperations
import com.github.conditioner.artemis.util.Maths
import java.awt.Color

/** Two-state switch animating children named with "slide" horizontally. */
open class ToggleSwitch(
    name: String,
    x: Double,
    y: Double,
    xScale: Double,
    yScale: Double,
    color: Color,
    private val minSlide: Int,
    private val maxSlide: Int,
    vararg children: DrawableElement,
) : CycleButton(name, x, y, xScale, yScale, color, 2, *children) {
    private var slideAmount: Double = 0.0
    private var prevUpdateTime: Long = 0
    private val slideElements = mutableListOf<DrawableElement>()

    init {
        for (child in children) {
            if (child.localName.contains("slide")) slideElements.add(child) else addChild(child)
        }
    }

    override fun render(left: Double, top: Double, xScale: Double, yScale: Double, color: Color) {
        val movement = (System.currentTimeMillis() - prevUpdateTime) / ((maxSlide - minSlide) / 4.0)
        slideAmount += if (value == 0) -movement else movement
        slideAmount = Maths.clamp(slideAmount, minSlide.toDouble(), maxSlide.toDouble())
        prevUpdateTime = System.currentTimeMillis()
        addChild(
            ElementGroup(
                "slideGroup",
                slideAmount,
                0.0,
                1.0,
                1.0,
                Color.WHITE,
                *slideElements.toTypedArray(),
            )
        )
        super.render(left, top, xScale, yScale, color)
    }

    override fun captureState(): MutableList<Any?> =
        ListOperations.combine(super.captureState(), listOf(prevUpdateTime, slideAmount))

    @JvmSuppressWildcards
    override fun restoreState(state: List<Any?>): ToggleSwitch {
        prevUpdateTime = state[1] as Long
        slideAmount = state[2] as Double
        super.restoreState(state)
        return this
    }
}
