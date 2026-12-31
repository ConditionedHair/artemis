package com.github.conditioner.artemis.mod.impl.volumetricclouds

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil
import kotlin.math.sqrt

class CloudMesh private constructor(val tile: CloudTile, val shape: CloudShape, val vertices: ByteBuffer) {
	val vertexCount: Int
		get() = vertices.limit() / VERTEX_BYTES / DRAW_ORDERS

	private class Puffs {
		var values = FloatArray(FIRST_CAPACITY * PUFF_SIZE)
		var count = 0

		fun add(x: Double, y: Float, z: Double, shade: Float) {
			val offset = count++ * PUFF_SIZE
			if (offset == values.size) values = values.copyOf(offset * 2)
			values[offset] = x.toFloat()
			values[offset + 1] = y
			values[offset + 2] = z.toFloat()
			values[offset + 3] = shade
		}
	}

	companion object {
		const val VERTEX_BYTES = 16
		const val SHAPE_OFFSET = 12
		private const val DRAW_ORDERS = 2
		private const val PUFF_SIZE = 4
		private const val VERTICES_PER_PUFF = 24
		private const val FIRST_CAPACITY = 256

		private const val ACROSS_SEED = 11
		private const val ALONG_SEED = 12
		private const val EDGE_SEED = 13
		private const val BASE_SEED = 14
		private const val SHADE_SEED = 15
		private const val STAGGER_SEED = 16
		private const val SPARSEST_EDGE = 0.1f
		private const val EDGE_FILL = 1.2f
		private const val BASE_DENSITY = 0.2f
		private const val BASE_SHARE = 0.5f

		private val CORNERS =
			intArrayOf(
				0b001, 0b101, 0b111, 0b011,
				0b000, 0b010, 0b110, 0b100,
				0b010, 0b011, 0b111, 0b110,
				0b000, 0b100, 0b101, 0b001,
				0b100, 0b110, 0b111, 0b101,
				0b000, 0b001, 0b011, 0b010,
			)

		fun build(tile: CloudTile, shape: CloudShape): CloudMesh {
			val puffs = scatter(tile, shape)
			val vertices =
				ByteBuffer
					.allocateDirect(DRAW_ORDERS * puffs.count * VERTICES_PER_PUFF * VERTEX_BYTES)
					.order(ByteOrder.nativeOrder())
			val rising = (0 until puffs.count).map { it * PUFF_SIZE }.sortedBy { puffs.values[it + 1] }
			rising.forEach { write(vertices, puffs.values, it) }
			rising.asReversed().forEach { write(vertices, puffs.values, it) }
			vertices.rewind()
			return CloudMesh(tile, shape, vertices)
		}

		private fun scatter(tile: CloudTile, shape: CloudShape): Puffs {
			val puffs = Puffs()
			val spacing = shape.spacing.toDouble()
			for (gridX in gridRange(tile.x, spacing)) {
				for (gridZ in gridRange(tile.z, spacing)) {
					val density = CloudNoise.density(gridX * spacing, gridZ * spacing, shape.coverage)
					if (density <= 0f) continue
					if (CloudNoise.random(gridX, gridZ, EDGE_SEED) > SPARSEST_EDGE + density * EDGE_FILL) continue
					val x = (gridX + CloudNoise.random(gridX, gridZ, ACROSS_SEED)) * spacing - tile.originX
					val z = (gridZ + CloudNoise.random(gridX, gridZ, ALONG_SEED)) * spacing - tile.originZ
					val shade = CloudNoise.random(gridX, gridZ, SHADE_SEED)
					val stagger = (CloudNoise.random(gridX, gridZ, STAGGER_SEED) * 2f - 1f) * CloudShape.STAGGER
					puffs.add(x, shape.thickness * density * sqrt(density) + stagger, z, shade)
					if (density > BASE_DENSITY && CloudNoise.random(gridX, gridZ, BASE_SEED) < BASE_SHARE) {
						puffs.add(x, -shape.thickness * CloudShape.BASE_DEPTH * density + stagger, z, shade)
					}
				}
			}
			return puffs
		}

		private fun gridRange(tile: Int, spacing: Double) =
			ceil(tile * CloudTile.SIZE / spacing).toInt() until ceil((tile + 1) * CloudTile.SIZE / spacing).toInt()

		private fun write(target: ByteBuffer, puffs: FloatArray, offset: Int) {
			val shade = (puffs[offset + 3] * 255f).toInt().toByte()
			for (corner in CORNERS) {
				target.putFloat(puffs[offset]).putFloat(puffs[offset + 1]).putFloat(puffs[offset + 2])
				target.put(side(corner, 0b100)).put(side(corner, 0b010)).put(side(corner, 0b001)).put(shade)
			}
		}

		private fun side(corner: Int, axis: Int): Byte = if (corner and axis != 0) -1 else 0
	}
}
