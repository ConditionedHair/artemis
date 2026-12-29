package com.github.conditioner.artemis.mod.impl.skinlayers

import com.github.conditioner.artemis.mod.impl.skinlayers.SkinDirection.DOWN
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinDirection.EAST
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinDirection.NORTH
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinDirection.SOUTH
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinDirection.UP
import com.github.conditioner.artemis.mod.impl.skinlayers.SkinDirection.WEST

internal class SkinMeshBuilder(private val mask: SkinMask, private val box: SkinBox) {
	private class Side(
		val normal: SkinDirection,
		val right: SkinDirection,
		val down: SkinDirection,
		val columns: Int,
		val rows: Int,
		val u: Int,
		val v: Int,
	)

	private class Corner(val position: FloatArray, val u: Float, val v: Float)

	private val origin = intArrayOf(box.x, box.y, box.z)
	private val size = intArrayOf(box.width, box.height, box.depth)
	private val sides =
		with(box) {
			listOf(
				Side(WEST, NORTH, DOWN, depth, height, u, v + depth),
				Side(NORTH, EAST, DOWN, width, height, u + depth, v + depth),
				Side(EAST, SOUTH, DOWN, depth, height, u + depth + width, v + depth),
				Side(SOUTH, WEST, DOWN, width, height, u + depth + width + depth, v + depth),
				Side(UP, EAST, NORTH, width, depth, u + depth, v),
				Side(DOWN, EAST, NORTH, width, depth, u + depth + width, v),
			)
		}
	private val vertices = mutableListOf<Float>()
	private val directions = mutableListOf<SkinDirection>()

	fun build(): SkinMesh {
		val visibleSides = sides.filter { it.hasVisiblePixel() }
		visibleSides.forEach { it.addFace() }
		val faceCount = directions.size
		for (side in visibleSides) {
			for (direction in listOf(side.right, side.right.opposite, side.down, side.down.opposite)) side.addWalls(direction)
		}
		return SkinMesh(vertices.toFloatArray(), directions.toTypedArray(), faceCount)
	}

	private fun Side.visible(column: Int, row: Int): Boolean = mask.visible(u + column, v + row)

	private fun Side.hasVisiblePixel(): Boolean =
		(0 until rows).any { row -> (0 until columns).any { column -> visible(column, row) } }

	private fun Side.addFace() {
		val corners = listOf(0 to 0, columns to 0, columns to rows, 0 to rows)
		addQuad(corners.map { (column, row) -> corner(column, row, true, column.toFloat(), row.toFloat()) }, normal)
	}

	private fun Side.addWalls(direction: SkinDirection) {
		val vertical = direction.axis == right.axis
		val forward = direction == right || direction == down
		val lanes = if (vertical) columns else rows
		val steps = if (vertical) rows else columns
		for (lane in 0 until lanes) {
			var start = -1
			for (step in 0..steps) {
				val exposed = step < steps && if (vertical) exposed(lane, step, direction) else exposed(step, lane, direction)
				if (exposed && start < 0) start = step
				if (!exposed && start >= 0) {
					addWall(direction, vertical, if (forward) lane + 1 else lane, lane + 0.5f, start, step)
					start = -1
				}
			}
		}
	}

	private fun Side.addWall(
		direction: SkinDirection,
		vertical: Boolean,
		edge: Int,
		texel: Float,
		start: Int,
		end: Int,
	) {
		fun wallCorner(step: Int, outer: Boolean): Corner =
			if (vertical) {
				corner(edge, step, outer, texel, step.toFloat())
			} else {
				corner(step, edge, outer, step.toFloat(), texel)
			}
		addQuad(
			listOf(wallCorner(start, true), wallCorner(end, true), wallCorner(end, false), wallCorner(start, false)),
			direction,
		)
	}

	private fun Side.exposed(column: Int, row: Int, direction: SkinDirection): Boolean =
		visible(column, row) && !visibleBeyond(column, row, direction)

	private fun Side.visibleBeyond(column: Int, row: Int, direction: SkinDirection): Boolean {
		val nextColumn = column + if (direction.axis == right.axis) direction.sign * right.sign else 0
		val nextRow = row + if (direction.axis == down.axis) direction.sign * down.sign else 0
		if (nextColumn in 0 until columns && nextRow in 0 until rows) return visible(nextColumn, nextRow)
		val pixel = FloatArray(3)
		pixel[right.axis] = along(right, column + 0.5f)
		pixel[down.axis] = along(down, row + 0.5f)
		pixel[normal.axis] = along(normal.opposite, 0.5f)
		val neighbour = sides.first { it.normal == direction }
		return neighbour.visible(distance(neighbour.right, pixel).toInt(), distance(neighbour.down, pixel).toInt())
	}

	private fun Side.corner(column: Int, row: Int, outer: Boolean, texelU: Float, texelV: Float): Corner {
		val position = FloatArray(3)
		position[right.axis] = grown(right.axis, along(right, column.toFloat()))
		position[down.axis] = grown(down.axis, along(down, row.toFloat()))
		val surface = along(normal.opposite, 0f)
		position[normal.axis] = if (outer) grown(normal.axis, surface) else surface
		return Corner(position, u + texelU, v + texelV)
	}

	private fun along(direction: SkinDirection, distance: Float): Float =
		if (direction.sign > 0) origin[direction.axis] + distance else origin[direction.axis] + size[direction.axis] - distance

	private fun distance(direction: SkinDirection, position: FloatArray): Float =
		(position[direction.axis] - along(direction, 0f)) * direction.sign

	private fun grown(axis: Int, coordinate: Float): Float =
		origin[axis] - box.grow + (coordinate - origin[axis]) * (size[axis] + 2 * box.grow) / size[axis]

	private fun addQuad(corners: List<Corner>, direction: SkinDirection) {
		for (corner in if (faces(corners, direction)) corners else corners.reversed()) {
			corner.position.mapTo(vertices) { it / PIXELS_PER_BLOCK }
			vertices += corner.u / SkinMask.SIZE
			vertices += corner.v / SkinMask.SIZE
		}
		directions += direction
	}

	private fun faces(corners: List<Corner>, direction: SkinDirection): Boolean {
		val (first, second, third) = corners.map { it.position }
		val next = (direction.axis + 1) % 3
		val last = (direction.axis + 2) % 3
		val cross = (second[next] - first[next]) * (third[last] - second[last]) -
			(second[last] - first[last]) * (third[next] - second[next])
		return cross * direction.sign > 0
	}

	private companion object {
		const val PIXELS_PER_BLOCK = 16f
	}
}
