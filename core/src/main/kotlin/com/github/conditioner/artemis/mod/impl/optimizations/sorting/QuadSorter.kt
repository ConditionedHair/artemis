package com.github.conditioner.artemis.mod.impl.optimizations.sorting

/**
 * Orders translucent quads back to front exactly as vanilla does on 1.8.9 and 1.21.10: a stable
 * sort by `Floats.compare(key[b], key[a])`, so larger keys (further quads) come first and equal
 * keys keep their original order. `Floats.compare` is `Float.compare`, a total order in which
 * `-0.0f` sits below `0.0f` and every NaN is equal and above positive infinity, so NaN keys lead.
 *
 * Large counts use a least-significant-digit radix sort on the keys' bit patterns, small ones an
 * insertion sort. Both run on reusable per-thread buffers, because 1.8.9 sorts on chunk workers.
 */
object QuadSorter {
	/** At or below this many quads an insertion sort beats the radix passes' fixed cost. */
	const val INSERTION_SORT_LIMIT = 48

	/**
	 * Below this many quads the radix passes' fixed cost (clearing and summing four 256-entry
	 * histograms) outweighs their linear time, and the JDK's in-place primitive sort is used.
	 */
	const val RADIX_SORT_MIN = 256

	private const val RADIX_BITS = 8
	private const val RADIX = 1 shl RADIX_BITS
	private const val RADIX_MASK = RADIX - 1
	private const val PASSES = Int.SIZE_BITS / RADIX_BITS
	private const val SIGN_DIGIT = RADIX shr 1

	private class Buffers {
		var entries = LongArray(0)
		var scratch = LongArray(0)
		var order = IntArray(0)
		val counts = IntArray(PASSES * RADIX)
	}

	private val buffers = ThreadLocal.withInitial(::Buffers)

	/**
	 * Fills `order[0 until count]` with quad indices, furthest first: `order[i]` is the original
	 * index of the quad that belongs at position `i`. Only the first [count] [keys] are read.
	 */
	fun sortFurthestFirst(keys: FloatArray, count: Int, order: IntArray) {
		require(count in 0..keys.size && count <= order.size) {
			"Cannot sort $count quads with ${keys.size} keys into ${order.size} slots"
		}
		if (count == 0) return
		val buffers = buffers.get()
		if (buffers.entries.size < count) {
			buffers.entries = LongArray(count)
			buffers.scratch = LongArray(count)
		}
		val entries = buffers.entries
		for (index in 0 until count) entries[index] = entry(keys[index], index)
		val sorted = when {
			count <= INSERTION_SORT_LIMIT -> entries.also { insertionSort(it, count) }
			// Entries are unique, so an unstable in-place sort still gives the stable order.
			count < RADIX_SORT_MIN -> entries.also { it.sort(0, count) }
			else -> radixSort(entries, buffers.scratch, count, buffers.counts)
		}
		for (position in 0 until count) order[position] = sorted[position].toInt()
	}

	/**
	 * Like [sortFurthestFirst], into this thread's reusable order buffer. The result is valid
	 * until the next call on the same thread; only its first [count] entries are meaningful.
	 */
	fun sortFurthestFirst(keys: FloatArray, count: Int): IntArray {
		val buffers = buffers.get()
		if (buffers.order.size < count) buffers.order = IntArray(count)
		sortFurthestFirst(keys, count, buffers.order)
		return buffers.order
	}

	/**
	 * One quad as a signed long whose ascending order is the wanted order. `floatToIntBits`
	 * collapses every NaN to one pattern, as `Float.compare` does. Flipping the magnitude bits of
	 * negative patterns gives an int that orders like `Float.compare`; its complement in the high
	 * half reverses that order, and the index in the low half keeps ties in their original order.
	 */
	private fun entry(key: Float, index: Int): Long {
		val bits = java.lang.Float.floatToIntBits(key)
		val ordered = bits xor ((bits shr 31) and Int.MAX_VALUE)
		return (ordered.inv().toLong() shl Int.SIZE_BITS) or index.toLong()
	}

	/** Entries are unique, because each carries its own index, so plain comparison is stable. */
	private fun insertionSort(entries: LongArray, count: Int) {
		for (next in 1 until count) {
			val entry = entries[next]
			var slot = next
			while (slot > 0 && entries[slot - 1] > entry) {
				entries[slot] = entries[slot - 1]
				slot--
			}
			entries[slot] = entry
		}
	}

	/**
	 * Sorts on the high 32 bits only: the low halves are indices already in ascending order, and
	 * every pass is stable. Passes whose digit is the same for every entry are skipped. Returns
	 * whichever of the two arrays holds the result.
	 */
	private fun radixSort(entries: LongArray, scratch: LongArray, count: Int, counts: IntArray): LongArray {
		counts.fill(0)
		for (index in 0 until count) {
			val high = (entries[index] ushr Int.SIZE_BITS).toInt()
			counts[high and RADIX_MASK]++
			counts[RADIX + ((high ushr RADIX_BITS) and RADIX_MASK)]++
			counts[2 * RADIX + ((high ushr (2 * RADIX_BITS)) and RADIX_MASK)]++
			counts[3 * RADIX + ((high ushr (3 * RADIX_BITS)) xor SIGN_DIGIT)]++
		}
		var source = entries
		var target = scratch
		for (pass in 0 until PASSES) {
			val base = pass * RADIX
			val shift = Int.SIZE_BITS + pass * RADIX_BITS
			// The top digit's sign bit is flipped so that the signed high half sorts as unsigned digits.
			val flip = if (pass == PASSES - 1) SIGN_DIGIT else 0
			val first = ((source[0] ushr shift).toInt() and RADIX_MASK) xor flip
			if (counts[base + first] == count) continue
			var offset = 0
			for (bucket in base until base + RADIX) {
				val size = counts[bucket]
				counts[bucket] = offset
				offset += size
			}
			for (index in 0 until count) {
				val entry = source[index]
				val bucket = base + (((entry ushr shift).toInt() and RADIX_MASK) xor flip)
				target[counts[bucket]++] = entry
			}
			val swap = source
			source = target
			target = swap
		}
		return source
	}
}
