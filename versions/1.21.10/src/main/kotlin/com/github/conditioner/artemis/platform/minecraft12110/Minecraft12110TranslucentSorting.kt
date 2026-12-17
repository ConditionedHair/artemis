package com.github.conditioner.artemis.platform.minecraft12110

import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.mod.impl.optimizations.sorting.QuadSorter
import it.unimi.dsi.fastutil.ints.IntArrays
import it.unimi.dsi.fastutil.ints.IntComparator

/**
 * The quad order for `VertexSorting.byDistance`, used by section translucency resorts on the
 * section compile workers and by immediate-mode buffers on the render thread. Gives vanilla's
 * exact order either way.
 */
internal object Minecraft12110TranslucentSorting {
	/**
	 * Vanilla's merge sort with [comparator] (`Floats.compare(keys[b], keys[a])`) when the setting
	 * is off; otherwise [QuadSorter] writes the same order straight into vanilla's identity [order].
	 */
	fun sort(order: IntArray, comparator: Any, keys: FloatArray) {
		if (OptimizationsMod.instance?.fastTranslucentSortingActive != true || order.size > keys.size) {
			IntArrays.mergeSort(order, comparator as IntComparator)
			return
		}
		QuadSorter.sortFurthestFirst(keys, order.size, order)
	}
}
