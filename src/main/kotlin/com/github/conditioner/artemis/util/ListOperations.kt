package com.github.conditioner.artemis.util

/** Collection operations that leave their inputs unchanged. */
object ListOperations {
    /** Returns a mutable copy containing the first list followed by the second. */
    @JvmStatic
    fun <T> combine(first: List<T>, second: List<T>): MutableList<T> =
        first.toMutableList().apply { addAll(second) }

    /** Returns the sum, or zero for an empty list. Null elements are not supported. */
    @JvmStatic fun sum(values: List<Double>): Double = values.sum()

    /** Returns the arithmetic mean, or NaN for an empty list. */
    @JvmStatic fun average(values: List<Double>): Double = values.average()
}
