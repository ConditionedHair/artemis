package com.github.conditioner.artemis.mod.impl.optimizations.terrain

import kotlin.math.abs

/**
 * What a [SectionVisibilitySearch] asks of the game about one grid slot. Slots are indexed as
 * `(z * sizeY + y) * sizeX + x`, which is 1.8.9's `ViewFrustum.renderChunks` layout.
 */
interface SectionGraph {
	/**
	 * Whether the frame's frustum contains the section in [section]. Called once per section and
	 * search, for exactly the sections vanilla tests and in the same order.
	 */
	fun inFrustum(section: Int): Boolean

	/**
	 * Bit `from * 6 + to` is set when sight can enter the section through face `from` and leave it
	 * through face `to` (faces in [SectionFacing] order).
	 */
	fun visibility(section: Int): Long
}

/** Minecraft's facing order. The opposite of a face is `face xor 1`. */
object SectionFacing {
	const val DOWN = 0
	const val UP = 1
	const val NORTH = 2
	const val SOUTH = 3
	const val WEST = 4
	const val EAST = 5
	const val COUNT = 6

	internal const val NONE = 7

	/** Section steps per face, matching `EnumFacing.getFrontOffsetX/Y/Z`. */
	val offsetX = intArrayOf(0, 0, 0, 0, -1, 1)
	val offsetY = intArrayOf(-1, 1, 0, 0, 0, 0)
	val offsetZ = intArrayOf(0, 0, -1, 1, 0, 0)

	/** Every face to every face, as a fully open section reports. */
	const val ALL_VISIBLE: Long = (1L shl (COUNT * COUNT)) - 1
}

/**
 * The breadth-first chunk-section search of 1.8.9's `RenderGlobal.setupTerrain`, over plain arrays.
 * One instance keeps its buffers between searches, so a search allocates nothing once they have
 * grown to the grid. Not thread-safe.
 *
 * The result is exactly vanilla's `renderInfos` order: the seeds as given, then sections in the order
 * vanilla's queue reaches them. A neighbour is skipped, in vanilla's order, when
 * 1. [followVisibility] (`renderChunksMany`) is on and the path so far already stepped the opposite way;
 * 2. [followVisibility] is on and the section was entered through a face that cannot see the
 *    neighbour's face;
 * 3. it is out of range: more than [renderDistance] sections from the camera on X or Z, or outside
 *    section Y 0-15 (blocks 0-255) or the grid's height;
 * 4. it was already reached this search (vanilla's `setFrameIndex`; seeds count as reached);
 * 5. [SectionGraph.inFrustum] rejects it. A rejected section stays reached.
 *
 * Like vanilla's `getRenderChunkOffset`, the range check uses each slot's stored position and the
 * neighbour is whichever section occupies the slot that position wraps to, even when the stored
 * positions lag the camera.
 */
class SectionVisibilitySearch {
	private var stamps = IntArray(0)
	private var epoch = 0
	private var sections = IntArray(0)
	private var paths = IntArray(0)

	/** The last search's result, in its first [count] entries. Overwritten by the next search. */
	val order: IntArray
		get() = sections

	var count = 0
		private set

	/**
	 * @param columnX section X coordinate stored in each grid column (the same for every slot of a column)
	 * @param rowZ section Z coordinate stored in each grid row
	 * @param cameraX section X coordinate of the camera
	 * @param cameraZ section Z coordinate of the camera
	 * @param seeds grid slots already queued and marked reached, entered from no face
	 * @return [count]
	 */
	fun search(
		sizeX: Int,
		sizeY: Int,
		sizeZ: Int,
		columnX: IntArray,
		rowZ: IntArray,
		cameraX: Int,
		cameraZ: Int,
		renderDistance: Int,
		followVisibility: Boolean,
		seeds: IntArray,
		seedCount: Int,
		graph: SectionGraph,
	): Int {
		require(sizeX > 0 && sizeY > 0 && sizeZ > 0) { "Empty section grid" }
		require(columnX.size >= sizeX && rowZ.size >= sizeZ) { "Missing column or row positions" }
		require(seedCount in 0..seeds.size) { "Seed count out of range" }
		val total = sizeX * sizeY * sizeZ
		for (i in 0 until seedCount) require(seeds[i] in 0 until total) { "Seed outside the grid" }
		prepare(total, seedCount)
		val epoch = nextEpoch()
		val stamps = stamps
		val sections = sections
		val paths = paths
		val maxY = minOf(sizeY, MAX_SECTION_Y)
		var tail = 0
		for (i in 0 until seedCount) {
			val seed = seeds[i]
			stamps[seed] = epoch
			sections[tail] = seed
			paths[tail] = SectionFacing.NONE
			tail++
		}
		var head = 0
		while (head < tail) {
			val section = sections[head]
			val meta = paths[head]
			head++
			val entered = meta and FACE_MASK
			val path = meta ushr PATH_SHIFT
			val gridX = section % sizeX
			val gridY = section / sizeX % sizeY
			val gridZ = section / sizeX / sizeY
			val visibility = if (followVisibility && entered != SectionFacing.NONE) graph.visibility(section) else 0L
			val fromShift = (entered xor 1) * SectionFacing.COUNT
			for (face in 0 until SectionFacing.COUNT) {
				if (followVisibility) {
					if (path and (1 shl (face xor 1)) != 0) continue
					if (entered != SectionFacing.NONE && (visibility ushr (fromShift + face)) and 1L == 0L) continue
				}
				val x = columnX[gridX] + SectionFacing.offsetX[face]
				val y = gridY + SectionFacing.offsetY[face]
				val z = rowZ[gridZ] + SectionFacing.offsetZ[face]
				if (abs(cameraX - x) > renderDistance || y < 0 || y >= maxY || abs(cameraZ - z) > renderDistance) continue
				val neighbour = (Math.floorMod(z, sizeZ) * sizeY + y) * sizeX + Math.floorMod(x, sizeX)
				if (stamps[neighbour] == epoch) continue
				stamps[neighbour] = epoch
				if (!graph.inFrustum(neighbour)) continue
				sections[tail] = neighbour
				paths[tail] = face or ((path or (1 shl face)) shl PATH_SHIFT)
				tail++
			}
		}
		count = tail
		return tail
	}

	/** Each section is queued at most once, after the seeds, so the queue doubles as the result. */
	private fun prepare(total: Int, seedCount: Int) {
		if (stamps.size < total) {
			stamps = IntArray(total)
			epoch = 0
		}
		val capacity = total + seedCount
		if (sections.size < capacity) {
			sections = IntArray(capacity)
			paths = IntArray(capacity)
		}
	}

	private fun nextEpoch(): Int {
		if (epoch == Int.MAX_VALUE) {
			stamps.fill(0)
			epoch = 0
		}
		return ++epoch
	}

	private companion object {
		/** Vanilla rejects neighbours below block Y 0 or at 256 and above. */
		const val MAX_SECTION_Y = 16
		const val FACE_MASK = 7
		const val PATH_SHIFT = 3
	}
}
