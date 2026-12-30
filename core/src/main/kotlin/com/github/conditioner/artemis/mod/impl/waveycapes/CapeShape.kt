package com.github.conditioner.artemis.mod.impl.waveycapes

import com.github.conditioner.artemis.mod.impl.waveycapes.CapeSimulation.Companion.AXES
import com.github.conditioner.artemis.mod.impl.waveycapes.CapeSimulation.Companion.ROWS
import kotlin.math.sqrt

class CapeShape internal constructor(private val points: FloatArray) {
	fun write(sink: CapeVertexSink) {
		val top = Edge()
		val bottom = Edge()
		for (row in 0 until ROWS) {
			top.place(row, (row - 1).coerceAtLeast(0), row + 1)
			bottom.place(row + 1, row, (row + 2).coerceAtMost(ROWS))
			sink.sides(top, bottom, row)
			if (row == 0) sink.top(top)
			if (row == ROWS - 1) sink.bottom(bottom)
		}
	}

	private fun CapeVertexSink.sides(top: Edge, bottom: Edge, row: Int) {
		val v = row + 1F
		val below = v + 1F
		top.face(this, RIGHT, OUTER, OUTER_U + WIDTH, v, 1F)
		top.face(this, LEFT, OUTER, OUTER_U, v, 1F)
		bottom.face(this, LEFT, OUTER, OUTER_U, below, 1F)
		bottom.face(this, RIGHT, OUTER, OUTER_U + WIDTH, below, 1F)

		top.face(this, LEFT, INNER, INNER_U + WIDTH, v, -1F)
		top.face(this, RIGHT, INNER, INNER_U, v, -1F)
		bottom.face(this, RIGHT, INNER, INNER_U, below, -1F)
		bottom.face(this, LEFT, INNER, INNER_U + WIDTH, below, -1F)

		top.side(this, LEFT, INNER, 0F, v)
		bottom.side(this, LEFT, INNER, 0F, below)
		bottom.side(this, LEFT, OUTER, 1F, below)
		top.side(this, LEFT, OUTER, 1F, v)

		top.side(this, RIGHT, OUTER, HEM_U, v)
		bottom.side(this, RIGHT, OUTER, HEM_U, below)
		bottom.side(this, RIGHT, INNER, HEM_U + 1F, below)
		top.side(this, RIGHT, INNER, HEM_U + 1F, v)
	}

	private fun CapeVertexSink.top(edge: Edge) {
		edge.end(this, RIGHT, INNER, OUTER_U + WIDTH, 0F, -1F)
		edge.end(this, LEFT, INNER, OUTER_U, 0F, -1F)
		edge.end(this, LEFT, OUTER, OUTER_U, 1F, -1F)
		edge.end(this, RIGHT, OUTER, OUTER_U + WIDTH, 1F, -1F)
	}

	private fun CapeVertexSink.bottom(edge: Edge) {
		edge.end(this, RIGHT, INNER, HEM_U + WIDTH, 0F, 1F)
		edge.end(this, RIGHT, OUTER, HEM_U + WIDTH, 1F, 1F)
		edge.end(this, LEFT, OUTER, HEM_U, 1F, 1F)
		edge.end(this, LEFT, INNER, HEM_U, 0F, 1F)
	}

	private inner class Edge {
		private var x = 0F
		private var y = 0F
		private var z = 0F
		private var alongX = 0F
		private var alongY = 0F
		private var alongZ = 0F
		private var acrossX = 0F
		private var acrossY = 0F
		private var acrossZ = 0F
		private var normalX = 0F
		private var normalY = 0F
		private var normalZ = 0F

		fun place(row: Int, from: Int, to: Int) {
			x = points[row * AXES]
			y = points[row * AXES + 1]
			z = points[row * AXES + 2]
			alongX = points[to * AXES] - points[from * AXES]
			alongY = points[to * AXES + 1] - points[from * AXES + 1]
			alongZ = points[to * AXES + 2] - points[from * AXES + 2]
			val length = sqrt(alongX * alongX + alongY * alongY + alongZ * alongZ).coerceAtLeast(MIN_LENGTH)
			alongX /= length
			alongY /= length
			alongZ /= length
			val width = sqrt((1 - alongX * alongX).coerceAtLeast(MIN_LENGTH))
			acrossX = width
			acrossY = -alongX * alongY / width
			acrossZ = -alongX * alongZ / width
			normalX = acrossY * alongZ - acrossZ * alongY
			normalY = acrossZ * alongX - acrossX * alongZ
			normalZ = acrossX * alongY - acrossY * alongX
		}

		fun face(sink: CapeVertexSink, side: Float, depth: Float, u: Float, v: Float, facing: Float) =
			emit(sink, side, depth, u, v, normalX * facing, normalY * facing, normalZ * facing)

		fun side(sink: CapeVertexSink, side: Float, depth: Float, u: Float, v: Float) =
			emit(sink, side, depth, u, v, acrossX * side, acrossY * side, acrossZ * side)

		fun end(sink: CapeVertexSink, side: Float, depth: Float, u: Float, v: Float, facing: Float) =
			emit(sink, side, depth, u, v, alongX * facing, alongY * facing, alongZ * facing)

		private fun emit(
			sink: CapeVertexSink,
			side: Float,
			depth: Float,
			u: Float,
			v: Float,
			facingX: Float,
			facingY: Float,
			facingZ: Float,
		) {
			val reach = side * WIDTH / 2
			sink.vertex(
				(x + acrossX * reach + normalX * depth) / PIXELS_PER_BLOCK,
				(y + acrossY * reach + normalY * depth) / PIXELS_PER_BLOCK,
				(z + acrossZ * reach + normalZ * depth) / PIXELS_PER_BLOCK,
				u / TEXTURE_WIDTH,
				v / TEXTURE_HEIGHT,
				facingX,
				facingY,
				facingZ,
			)
		}
	}

	private companion object {
		const val PIXELS_PER_BLOCK = 16F
		const val TEXTURE_WIDTH = 64F
		const val TEXTURE_HEIGHT = 32F
		const val WIDTH = 10F
		const val LEFT = 1F
		const val RIGHT = -1F
		const val INNER = 0F
		const val OUTER = 1F
		const val OUTER_U = 1F
		const val HEM_U = 11F
		const val INNER_U = 12F
		const val MIN_LENGTH = 1e-4F
	}
}
