// Ported from LogisticsCraft/OcclusionCulling at b3b6fdd73e05b179b8579b0a6205463c26f4285c (MIT).
// License: META-INF/licenses/OcclusionCulling-LICENSE.txt
package com.github.conditioner.artemis.mod.impl.optimizations.culling.occlusion

import java.util.BitSet
import kotlin.math.abs

/**
 * Voxel ray tracer: a box is visible when a ray from the viewer reaches one of its outward faces
 * without entering an opaque full block. Results are cached per block until [resetCache].
 *
 * The arithmetic matches the original exactly, including its float rounding of the first step
 * distance, because a different rounding changes which blocks a grazing ray visits.
 * `OcclusionCullingInstanceTest` checks this against results recorded from the original.
 */
internal class OcclusionCullingInstance(
	private val reach: Int,
	private val provider: DataProvider,
	private val cache: OcclusionCache = ArrayOcclusionCache(reach),
	private val aabbExpansion: Double = 0.5,
) {
	// Reused between calls. The skip list grows for unusually large boxes.
	private val skipList = BitSet()
	private val targetPoints = Array(OFFSET_X.size + 1) { Vec3d(0.0, 0.0, 0.0) }
	private val targetPos = Vec3d(0.0, 0.0, 0.0)
	private val rayDirection = Vec3d(0.0, 0.0, 0.0)
	private val cameraPos = IntArray(3)
	private var allowRayChecks = false
	private val lastHitBlock = IntArray(3)
	private var allowWallClipping = false

	/** True when any part of the box can be seen. Any failure answers true. */
	fun isAABBVisible(aabbMin: Vec3d, aabbMax: Vec3d, viewerPosition: Vec3d): Boolean =
		try {
			traceAABB(aabbMin, aabbMax, viewerPosition)
		} catch (failure: Throwable) {
			failure.printStackTrace()
			true
		}

	fun resetCache() = cache.resetCache()

	private fun traceAABB(aabbMin: Vec3d, aabbMax: Vec3d, viewerPosition: Vec3d): Boolean {
		val maxX = blockFloor(aabbMax.x + aabbExpansion)
		val maxY = blockFloor(aabbMax.y + aabbExpansion)
		val maxZ = blockFloor(aabbMax.z + aabbExpansion)
		val minX = blockFloor(aabbMin.x - aabbExpansion)
		val minY = blockFloor(aabbMin.y - aabbExpansion)
		val minZ = blockFloor(aabbMin.z - aabbExpansion)

		cameraPos[0] = blockFloor(viewerPosition.x)
		cameraPos[1] = blockFloor(viewerPosition.y)
		cameraPos[2] = blockFloor(viewerPosition.z)

		val relX = Relative.from(minX, maxX, cameraPos[0])
		val relY = Relative.from(minY, maxY, cameraPos[1])
		val relZ = Relative.from(minZ, maxZ, cameraPos[2])
		// The viewer is inside the box.
		if (relX == Relative.INSIDE && relY == Relative.INSIDE && relZ == Relative.INSIDE) return true

		skipList.clear()
		// Cached answers first: one visible block decides; occluding ones are skipped below.
		var id = 0
		for (x in minX..maxX) {
			for (y in minY..maxY) {
				for (z in minZ..maxZ) {
					val cached = cacheValue(x, y, z)
					if (cached == 1) return true
					if (cached != 0) skipList.set(id)
					id++
				}
			}
		}

		// The cache only becomes valid after the first wall is hit.
		allowRayChecks = false
		id = 0
		for (x in minX..maxX) {
			var faceEdgeX = 0
			var visibleFaceX = 0
			if (x == minX) faceEdgeX = faceEdgeX or ON_MIN_X
			if (x == maxX) faceEdgeX = faceEdgeX or ON_MAX_X
			if (x == minX && relX == Relative.POSITIVE) visibleFaceX = visibleFaceX or ON_MIN_X
			if (x == maxX && relX == Relative.NEGATIVE) visibleFaceX = 0 or ON_MAX_X
			for (y in minY..maxY) {
				var faceEdgeY = faceEdgeX
				var visibleFaceY = visibleFaceX
				if (y == minY) faceEdgeY = faceEdgeY or ON_MIN_Y
				if (y == maxY) faceEdgeY = faceEdgeY or ON_MAX_Y
				if (y == minY && relY == Relative.POSITIVE) visibleFaceY = visibleFaceY or ON_MIN_Y
				if (y == maxY && relY == Relative.NEGATIVE) visibleFaceY = visibleFaceY or ON_MAX_Y
				for (z in minZ..maxZ) {
					var faceEdge = faceEdgeY
					var visibleFace = visibleFaceY
					if (z == minZ) faceEdge = faceEdge or ON_MIN_Z
					if (z == maxZ) faceEdge = faceEdge or ON_MAX_Z
					if (z == minZ && relZ == Relative.POSITIVE) visibleFace = visibleFace or ON_MIN_Z
					if (z == maxZ && relZ == Relative.NEGATIVE) visibleFace = visibleFace or ON_MAX_Z
					if (skipList.get(id)) {
						// Already traced, and hidden.
						id++
						continue
					}
					if (visibleFace != 0) {
						targetPos.set(x.toDouble(), y.toDouble(), z.toDouble())
						if (isVoxelVisible(viewerPosition, targetPos, faceEdge, visibleFace)) return true
					}
					id++
				}
			}
		}
		return false
	}

	/**
	 * Traces to the sample points of [position]'s faces in [visibleOnFace]. Corners are added when
	 * [faceData] says the block lies on more than that one face of the box.
	 */
	private fun isVoxelVisible(viewerPosition: Vec3d, position: Vec3d, faceData: Int, visibleOnFace: Int): Boolean {
		// One bit per sample point. Each face adds its own points, and corners when the block lies on another face too.
		var dots = 0
		if (visibleOnFace and ON_MIN_X != 0) {
			dots = dots or MIN_X_DOTS
			if (faceData and ON_MIN_X.inv() != 0) dots = dots or MIN_X_EDGE_DOTS
		}
		if (visibleOnFace and ON_MIN_Y != 0) {
			dots = dots or MIN_Y_DOTS
			if (faceData and ON_MIN_Y.inv() != 0) dots = dots or MIN_Y_EDGE_DOTS
		}
		if (visibleOnFace and ON_MIN_Z != 0) {
			dots = dots or MIN_Z_DOTS
			if (faceData and ON_MIN_Z.inv() != 0) dots = dots or MIN_Z_EDGE_DOTS
		}
		if (visibleOnFace and ON_MAX_X != 0) {
			dots = dots or MAX_X_DOTS
			if (faceData and ON_MAX_X.inv() != 0) dots = dots or MAX_X_EDGE_DOTS
		}
		if (visibleOnFace and ON_MAX_Y != 0) {
			dots = dots or MAX_Y_DOTS
			if (faceData and ON_MAX_Y.inv() != 0) dots = dots or MAX_Y_EDGE_DOTS
		}
		if (visibleOnFace and ON_MAX_Z != 0) {
			dots = dots or MAX_Z_DOTS
			if (faceData and ON_MAX_Z.inv() != 0) dots = dots or MAX_Z_EDGE_DOTS
		}
		// Lowest index first, as in the original: the first point's block is the one cached.
		var targetSize = 0
		var remaining = dots
		while (remaining != 0) {
			val dot = Integer.numberOfTrailingZeros(remaining)
			remaining = remaining and (remaining - 1)
			targetPoints[targetSize++].setAdd(position, OFFSET_X[dot], OFFSET_Y[dot], OFFSET_Z[dot])
		}
		return isVisible(viewerPosition, targetPoints, targetSize)
	}

	/** True when the ray from [rayOrigin] along [rayDir] crosses block [b] before reaching the origin. */
	private fun rayIntersection(b: IntArray, rayOrigin: Vec3d, rayDir: Vec3d): Boolean {
		val inverseX = 1.0 / rayDir.x
		val inverseY = 1.0 / rayDir.y
		val inverseZ = 1.0 / rayDir.z

		val t1 = (b[0] - rayOrigin.x) * inverseX
		val t2 = (b[0] + 1 - rayOrigin.x) * inverseX
		val t3 = (b[1] - rayOrigin.y) * inverseY
		val t4 = (b[1] + 1 - rayOrigin.y) * inverseY
		val t5 = (b[2] - rayOrigin.z) * inverseZ
		val t6 = (b[2] + 1 - rayOrigin.z) * inverseZ

		val tMin = t1.coerceAtMost(t2).coerceAtLeast(t3.coerceAtMost(t4)).coerceAtLeast(
			t5.coerceAtMost(
				t6
			)
		)
		val tMax = t1.coerceAtLeast(t2).coerceAtMost(t3.coerceAtLeast(t4)).coerceAtMost(
			t5.coerceAtLeast(
				t6
			)
		)

		// The ray's line crosses the block, but behind the origin.
		if (tMax > 0) return false
		// The ray misses the block.
		if (tMin > tMax) return false
		return true
	}

	private fun isVisible(start: Vec3d, targets: Array<Vec3d>, size: Int): Boolean {
		val x = cameraPos[0]
		val y = cameraPos[1]
		val z = cameraPos[2]

		for (index in 0 until size) {
			val target = targets[index]
			val relativeX = start.x - target.x
			val relativeY = start.y - target.y
			val relativeZ = start.z - target.z

			// A ray towards the block that stopped the previous ray would stop there too.
			if (allowRayChecks && rayIntersection(lastHitBlock, start, rayDirection.set(relativeX, relativeY, relativeZ).normalize())) {
				continue
			}

			val dimensionX = abs(relativeX)
			val dimensionY = abs(relativeY)
			val dimensionZ = abs(relativeZ)

			// Ray length between cell borders, as a fraction of the whole ray.
			val dimFracX = 1.0 / dimensionX
			val dimFracY = 1.0 / dimensionY
			val dimFracZ = 1.0 / dimensionZ

			var intersectCount = 1
			val xInc: Int
			val yInc: Int
			val zInc: Int
			val tNextX: Double
			val tNextY: Double
			val tNextZ: Double

			// The first border distance is rounded through float, as the original does.
			if (dimensionX == 0.0) {
				xInc = 0
				tNextX = dimFracX
			} else if (target.x > start.x) {
				xInc = 1
				intersectCount += blockFloor(target.x) - x
				tNextX = ((x + 1 - start.x) * dimFracX).toFloat().toDouble()
			} else {
				xInc = -1
				intersectCount += x - blockFloor(target.x)
				tNextX = ((start.x - x) * dimFracX).toFloat().toDouble()
			}

			if (dimensionY == 0.0) {
				yInc = 0
				tNextY = dimFracY
			} else if (target.y > start.y) {
				yInc = 1
				intersectCount += blockFloor(target.y) - y
				tNextY = ((y + 1 - start.y) * dimFracY).toFloat().toDouble()
			} else {
				yInc = -1
				intersectCount += y - blockFloor(target.y)
				tNextY = ((start.y - y) * dimFracY).toFloat().toDouble()
			}

			if (dimensionZ == 0.0) {
				zInc = 0
				tNextZ = dimFracZ
			} else if (target.z > start.z) {
				zInc = 1
				intersectCount += blockFloor(target.z) - z
				tNextZ = ((z + 1 - start.z) * dimFracZ).toFloat().toDouble()
			} else {
				zInc = -1
				intersectCount += z - blockFloor(target.z)
				tNextZ = ((start.z - z) * dimFracZ).toFloat().toDouble()
			}

			val finished = stepRay(x, y, z, dimFracX, dimFracY, dimFracZ, intersectCount, xInc, yInc, zInc, tNextY, tNextX, tNextZ)
			provider.cleanup()
			if (finished) {
				cacheResult(targets[0], true)
				return true
			}
			allowRayChecks = true
		}
		cacheResult(targets[0], false)
		return false
	}

	/** Steps through [cells] - 1 cells (not the target's own); false when an opaque block stops the ray. */
	private fun stepRay(
		startX: Int,
		startY: Int,
		startZ: Int,
		distInX: Double,
		distInY: Double,
		distInZ: Double,
		cells: Int,
		xInc: Int,
		yInc: Int,
		zInc: Int,
		firstNextY: Double,
		firstNextX: Double,
		firstNextZ: Double,
	): Boolean {
		var currentX = startX
		var currentY = startY
		var currentZ = startZ
		var tNextX = firstNextX
		var tNextY = firstNextY
		var tNextZ = firstNextZ
		// Rays may pass through the walls around the viewer until they first reach open air.
		allowWallClipping = true
		var remaining = cells
		while (remaining > 1) {
			val cached = cacheValue(currentX, currentY, currentZ)
			if (cached == 2 && !allowWallClipping) {
				lastHitBlock[0] = currentX
				lastHitBlock[1] = currentY
				lastHitBlock[2] = currentZ
				return false
			}
			if (cached == 0) {
				if (!provider.prepareChunk(currentX shr 4, currentZ shr 4)) return false
				if (provider.isOpaqueFullCube(currentX, currentY, currentZ)) {
					if (!allowWallClipping) {
						cache.setLastHidden()
						lastHitBlock[0] = currentX
						lastHitBlock[1] = currentY
						lastHitBlock[2] = currentZ
						return false
					}
				} else {
					allowWallClipping = false
					cache.setLastVisible()
				}
			}
			if (cached == 1) allowWallClipping = false

			if (tNextY < tNextX && tNextY < tNextZ) {
				currentY += yInc
				tNextY += distInY
			} else if (tNextX < tNextY && tNextX < tNextZ) {
				currentX += xInc
				tNextX += distInX
			} else {
				currentZ += zInc
				tNextZ += distInZ
			}
			remaining--
		}
		return true
	}

	/** -1 outside the cache, 0 unchecked, 1 visible, 2 occluding. */
	private fun cacheValue(x: Int, y: Int, z: Int): Int {
		val relativeX = x - cameraPos[0]
		val relativeY = y - cameraPos[1]
		val relativeZ = z - cameraPos[2]
		if (abs(relativeX) > reach - 2 || abs(relativeY) > reach - 2 || abs(relativeZ) > reach - 2) {
			return -1
		}
		return cache.getState(relativeX + reach, relativeY + reach, relativeZ + reach)
	}

	private fun cacheResult(vector: Vec3d, result: Boolean) {
		val x = blockFloor(vector.x) - cameraPos[0] + reach
		val y = blockFloor(vector.y) - cameraPos[1] + reach
		val z = blockFloor(vector.z) - cameraPos[2] + reach
		if (result) cache.setVisible(x, y, z) else cache.setHidden(x, y, z)
	}

	private enum class Relative {
		INSIDE,
		POSITIVE,
		NEGATIVE;

		companion object {
			fun from(min: Int, max: Int, pos: Int): Relative =
				when {
					max > pos && min > pos -> POSITIVE
					min < pos && max < pos -> NEGATIVE
					else -> INSIDE
				}
		}
	}

	private companion object {
		const val ON_MIN_X = 0x01
		const val ON_MAX_X = 0x02
		const val ON_MIN_Y = 0x04
		const val ON_MAX_Y = 0x08
		const val ON_MIN_Z = 0x10
		const val ON_MAX_Z = 0x20

		// Sample points inside a unit block: eight corners (0-7), then six face middles (8-13).
		val OFFSET_X = doubleArrayOf(0.05, 0.05, 0.05, 0.05, 0.95, 0.95, 0.95, 0.95, 0.05, 0.5, 0.5, 0.95, 0.5, 0.5)
		val OFFSET_Y = doubleArrayOf(0.05, 0.95, 0.95, 0.05, 0.05, 0.95, 0.95, 0.05, 0.5, 0.05, 0.5, 0.5, 0.95, 0.5)
		val OFFSET_Z = doubleArrayOf(0.05, 0.05, 0.95, 0.95, 0.05, 0.05, 0.95, 0.95, 0.5, 0.5, 0.05, 0.5, 0.5, 0.95)

		// The original's choice of points per face, kept as-is (minimum Z reuses minimum X's corners).
		const val MIN_X_DOTS = 1 shl 0 or (1 shl 8)
		const val MIN_X_EDGE_DOTS = 1 shl 1 or (1 shl 4) or (1 shl 5)
		const val MIN_Y_DOTS = 1 shl 0 or (1 shl 9)
		const val MIN_Y_EDGE_DOTS = 1 shl 3 or (1 shl 4) or (1 shl 7)
		const val MIN_Z_DOTS = 1 shl 0 or (1 shl 10)
		const val MIN_Z_EDGE_DOTS = 1 shl 1 or (1 shl 4) or (1 shl 5)
		const val MAX_X_DOTS = 1 shl 4 or (1 shl 11)
		const val MAX_X_EDGE_DOTS = 1 shl 5 or (1 shl 6) or (1 shl 7)
		const val MAX_Y_DOTS = 1 shl 1 or (1 shl 12)
		const val MAX_Y_EDGE_DOTS = 1 shl 2 or (1 shl 5) or (1 shl 6)
		const val MAX_Z_DOTS = 1 shl 2 or (1 shl 13)
		const val MAX_Z_EDGE_DOTS = 1 shl 3 or (1 shl 6) or (1 shl 7)
	}
}
