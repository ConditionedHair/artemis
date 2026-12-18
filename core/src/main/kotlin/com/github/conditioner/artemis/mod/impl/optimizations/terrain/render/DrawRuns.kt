package com.github.conditioner.artemis.mod.impl.optimizations.terrain.render

class DrawRuns {
	var size = 0
		private set

	var draws = 0
		private set

	var firsts = IntArray(INITIAL_DRAWS)
		private set

	var counts = IntArray(INITIAL_DRAWS)
		private set

	private var pages = IntArray(INITIAL_RUNS)
	private var origins = FloatArray(INITIAL_RUNS * 3)
	private var starts = IntArray(INITIAL_RUNS)

	fun page(run: Int): Int = pages[run]

	fun originX(run: Int): Float = origins[run * 3]

	fun originY(run: Int): Float = origins[run * 3 + 1]

	fun originZ(run: Int): Float = origins[run * 3 + 2]

	fun start(run: Int): Int = starts[run]

	fun length(run: Int): Int = (if (run + 1 < size) starts[run + 1] else draws) - starts[run]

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
