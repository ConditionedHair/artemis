package com.github.conditioner.artemis.perf

object GuiDrawCalls {
	enum class Kind {
		STRING,
		RECTANGLE,
		GRADIENT,
		IMAGE,
		ITEM,
		HOTBAR,
		DISC,
		ARC,
		HOLLOW_ARC,
		SCISSOR,
		TRIANGLE,
	}

	private val counts = LongArray(Kind.entries.size)
	private val previous = LongArray(Kind.entries.size)

	fun record(kind: Kind) {
		counts[kind.ordinal]++
	}

	fun last(kind: Kind): Long = previous[kind.ordinal]

	val lastTotal: Long
		get() = previous.sum()

	fun endFrame() {
		System.arraycopy(counts, 0, previous, 0, counts.size)
		counts.fill(0)
	}

	fun reset() {
		counts.fill(0)
		previous.fill(0)
	}
}
