package com.github.conditioner.artemis.platform.minecraft189

import com.github.conditioner.artemis.mod.impl.optimizations.OptimizationsMod
import com.github.conditioner.artemis.mod.impl.optimizations.sorting.QuadSorter
import java.util.Arrays

/**
 * The quad order for `WorldRenderer.sortVertexData`, which runs on chunk workers for translucent
 * sections and on the render thread for resorts. Gives vanilla's exact order either way.
 */
internal object Minecraft189TranslucentSorting {
	/**
	 * Vanilla's comparator over [distances] (`Floats.compare(d[b], d[a])`) when the setting is
	 * off; otherwise [QuadSorter]'s order, applied to the boxed indices vanilla's permutation
	 * loop reads, without allocating.
	 */
	fun sort(order: Array<Any?>, comparator: Comparator<Any?>, distances: FloatArray) {
		val count = order.size
		if (OptimizationsMod.instance?.fastTranslucentSortingActive != true || count > distances.size) {
			Arrays.sort(order, comparator)
			return
		}
		permute(order, QuadSorter.sortFurthestFirst(distances, count), count)
	}

	/**
	 * Sets `order[i]` to the old `order[gather[i]]` in place, one cycle at a time. Visited
	 * entries of [gather], which is this thread's scratch buffer, are marked by complementing them.
	 */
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
