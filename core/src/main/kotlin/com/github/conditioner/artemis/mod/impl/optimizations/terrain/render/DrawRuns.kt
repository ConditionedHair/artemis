package com.github.conditioner.artemis.mod.impl.optimizations.terrain.render

/**
 * One layer's draws, grouped into runs. A run is one page drawn with one translate to its region's
 * origin relative to the camera, as draws `start(run)` until `start(run) + length(run)` of
 * [firsts] and [counts] (in vertices). Runs and the draws inside them are in draw order. The arrays
 * grow as needed and are reused, so a layer of the same size or smaller allocates nothing.
 */
class DrawRuns {
	/** Number of runs. */
	var size = 0
		private set

	/** Number of draws across every run. */
	var draws = 0
		private set

	/** First vertex of each draw, indexed by `start(run) + i`. */
	var firsts = IntArray(INITIAL_DRAWS)
		private set

	/** Vertex count of each draw, indexed like [firsts]. */
	var counts = IntArray(INITIAL_DRAWS)
		private set

	private var pages = IntArray(INITIAL_RUNS)
	private var origins = FloatArray(INITIAL_RUNS * 3)
	private var starts = IntArray(INITIAL_RUNS)

	fun page(run: Int): Int = pages[run]

	fun originX(run: Int): Float = origins[run * 3]

	fun originY(run: Int): Float = origins[run * 3 + 1]

	fun originZ(run: Int): Float = origins[run * 3 + 2]

	/** Index of [run]'s first draw in [firsts] and [counts]. */
	fun start(run: Int): Int = starts[run]

	/** Number of draws in [run]. */
	fun length(run: Int): Int = (if (run + 1 < size) starts[run + 1] else draws) - starts[run]

	/** Total vertices across every draw. */
	fun vertices(): Long {
		var total = 0L
		for (i in 0 until draws) total += counts[i]
		return total
	}

	internal fun clear() {
		size = 0
		draws = 0
	}

	internal fun startRun(page: Int, originX: Float, originY: Float, originZ: Float) {
		if (size == pages.size) {
			val capacity = size * 2
			pages = pages.copyOf(capacity)
			origins = origins.copyOf(capacity * 3)
			starts = starts.copyOf(capacity)
		}
		pages[size] = page
		origins[size * 3] = originX
		origins[size * 3 + 1] = originY
		origins[size * 3 + 2] = originZ
		starts[size] = draws
		size++
	}

	/**
	 * Adds a draw to the last run. A draw that starts where the run's previous draw ends extends it
	 * instead, which draws the same vertices in the same order.
	 */
	internal fun addDraw(first: Int, count: Int) {
		check(size > 0) { "A draw needs a run" }
		if (draws > starts[size - 1] && firsts[draws - 1] + counts[draws - 1] == first) {
			counts[draws - 1] += count
			return
		}
		if (draws == firsts.size) {
			firsts = firsts.copyOf(draws * 2)
			counts = counts.copyOf(draws * 2)
		}
		firsts[draws] = first
		counts[draws] = count
		draws++
	}

	internal fun copyFrom(other: DrawRuns) {
		if (pages.size < other.size) {
			pages = IntArray(other.pages.size)
			origins = FloatArray(other.origins.size)
			starts = IntArray(other.starts.size)
		}
		if (firsts.size < other.draws) {
			firsts = IntArray(other.firsts.size)
			counts = IntArray(other.counts.size)
		}
		System.arraycopy(other.pages, 0, pages, 0, other.size)
		System.arraycopy(other.origins, 0, origins, 0, other.size * 3)
		System.arraycopy(other.starts, 0, starts, 0, other.size)
		System.arraycopy(other.firsts, 0, firsts, 0, other.draws)
		System.arraycopy(other.counts, 0, counts, 0, other.draws)
		size = other.size
		draws = other.draws
	}

	private companion object {
		const val INITIAL_RUNS = 16
		const val INITIAL_DRAWS = 256
	}
}
