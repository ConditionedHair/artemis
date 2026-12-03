package com.github.conditioner.artemis.util

/** Numeric helpers shared by layout and HUD calculations. */
object Maths {
    /** Rounds using Math.round, then narrows the result to an int. */
    @JvmStatic fun round(value: Double): Int = Math.round(value).toInt()

    /** NaN propagates; reversed limits return the minimum. */
    @JvmStatic
    fun clamp(value: Double, minimum: Double, maximum: Double): Double =
        Math.max(Math.min(value, maximum), minimum)

    /** Constrains the trailing edge, with the minimum taking precedence if it cannot fit. */
    @JvmStatic
    fun clampPosition(
        position: Double,
        extent: Double,
        minimum: Double,
        maximum: Double,
    ): Double = Math.max(Math.min(position + extent, maximum) - extent, minimum)

    /** Inclusive limits. NaN is never in bounds. */
    @JvmStatic
    fun isInBounds(value: Double, minimum: Double, maximum: Double): Boolean =
        value in minimum..maximum
}
