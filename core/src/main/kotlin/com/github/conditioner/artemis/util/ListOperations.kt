package com.github.conditioner.artemis.util

object ListOperations {
	@JvmStatic
	fun <T> combine(first: List<T>, second: List<T>): MutableList<T> =
		first.toMutableList().apply { addAll(second) }

	@JvmStatic fun sum(values: List<Double>): Double = values.sum()

	@JvmStatic fun average(values: List<Double>): Double = values.average()
}
