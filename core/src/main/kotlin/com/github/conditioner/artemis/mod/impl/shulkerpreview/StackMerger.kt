package com.github.conditioner.artemis.mod.impl.shulkerpreview

class MergedStack<T>(val first: T, var count: Int)

object StackMerger {
	fun <T> merge(stacks: List<T>, count: (T) -> Int, matches: (T, T) -> Boolean): List<MergedStack<T>> {
		val merged = mutableListOf<MergedStack<T>>()
		for (stack in stacks) {
			val known = merged.firstOrNull { matches(it.first, stack) }
			if (known != null) known.count += count(stack) else merged += MergedStack(stack, count(stack))
		}
		return merged.sortedByDescending { it.count }
	}

	fun shorten(count: Int): String {
		if (count < 1000) return count.toString()
		val hundreds = count / 100
		return if (hundreds % 10 == 0) "${hundreds / 10}k" else "${hundreds / 10}.${hundreds % 10}k"
	}
}
