package com.github.conditioner.artemis.mod.impl.skinlayers

class SkinMask private constructor(private val rows: LongArray) {
	fun visible(x: Int, y: Int): Boolean = rows[y] ushr x and 1L != 0L

	companion object {
		const val SIZE = 64
		private const val HIGHEST_DISCARDED_ALPHA = 25

		fun of(width: Int, height: Int, alpha: (Int, Int) -> Int): SkinMask? {
			if (width != SIZE || height != SIZE) return null
			return SkinMask(
				LongArray(SIZE) { y ->
					(0 until SIZE).fold(0L) { row, x -> if (alpha(x, y) > HIGHEST_DISCARDED_ALPHA) row or (1L shl x) else row }
				},
			)
		}
	}
}
