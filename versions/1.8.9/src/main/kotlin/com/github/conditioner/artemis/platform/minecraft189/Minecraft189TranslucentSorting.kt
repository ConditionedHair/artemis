package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.mod.impl.optimizations.sorting.QuadSorter
import java.util.Arrays

internal object Minecraft189TranslucentSorting {
	fun sort(order: Array<Any?>, comparator: Comparator<Any?>, distances: FloatArray) {
		val count = order.size
		if (OptimizationsMod.instance?.fastTranslucentSortingActive != true || count > distances.size) {
			Arrays.sort(order, comparator)
			return
		}
		permute(order, QuadSorter.sortFurthestFirst(distances, count), count)
	}

	private fun permute(order: Array<Any?>, gather: IntArray, count: Int) {
		for (start in 0 until count) {
			if (gather[start] < 0) continue
			val first = order[start]
			var slot = start
			while (true) {
				val from = gather[slot]
				gather[slot] = from.inv()
				if (from == start) {
					order[slot] = first
					break
				}
				order[slot] = order[from]
				slot = from
			}
		}
	}
}
