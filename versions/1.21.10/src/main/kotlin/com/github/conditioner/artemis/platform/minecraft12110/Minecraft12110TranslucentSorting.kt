package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.mod.impl.optimizations.sorting.QuadSorter
import it.unimi.dsi.fastutil.ints.IntArrays
import it.unimi.dsi.fastutil.ints.IntComparator

internal object Minecraft12110TranslucentSorting {
	fun sort(order: IntArray, comparator: Any, keys: FloatArray) {
		if (OptimizationsMod.instance?.fastTranslucentSortingActive != true || order.size > keys.size) {
			IntArrays.mergeSort(order, comparator as IntComparator)
			return
		}
		QuadSorter.sortFurthestFirst(keys, order.size, order)
	}
}
