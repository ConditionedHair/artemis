package com.github.conditioner.artemis.mod.impl.optimizations.terrain

import kotlin.math.abs

interface SectionGraph {
	fun inFrustum(section: Int): Boolean

	fun visibility(section: Int): Long
}

object SectionFacing {
	const val DOWN = 0
	const val UP = 1
	const val NORTH = 2
	const val SOUTH = 3
	const val WEST = 4
	const val EAST = 5
	const val COUNT = 6

	internal const val NONE = 7

	val offsetX = intArrayOf(0, 0, 0, 0, -1, 1)
	val offsetY = intArrayOf(-1, 1, 0, 0, 0, 0)
	val offsetZ = intArrayOf(0, 0, -1, 1, 0, 0)

	const val ALL_VISIBLE: Long = (1L shl (COUNT * COUNT)) - 1
}

class SectionVisibilitySearch {
	private var stamps = IntArray(0)
	private var epoch = 0
	private var sections = IntArray(0)
	private var paths = IntArray(0)

	val order: IntArray
		get() = sections

	var count = 0
		private set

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
		const val MAX_SECTION_Y = 16
		const val FACE_MASK = 7
		const val PATH_SHIFT = 3
	}
}
