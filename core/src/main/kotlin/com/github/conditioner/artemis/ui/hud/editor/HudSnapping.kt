package com.github.conditioner.artemis.ui.hud.editor

import com.github.conditioner.artemis.client.ArtemisClient.platform
import com.github.conditioner.artemis.client.ClientPreferences
import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.util.Maths
import kotlin.math.abs
import kotlin.math.roundToInt

internal enum class SnapMode {
	FREE,
	GRID,
	EDGES;

	companion object {
		val freePlacement: Boolean
			get() = platform.input.isDown(KeyMapping.KEY_LSHIFT) || platform.input.isDown(KeyMapping.KEY_RSHIFT)

		val current: SnapMode
			get() =
				when {
					freePlacement -> FREE
					ClientPreferences.hudGrid.value -> GRID
					ClientPreferences.hudSnap.value -> EDGES
					else -> FREE
				}
	}
}

internal class HudSnapping(val mode: SnapMode, others: List<HudBox>) {
	val x = SnapAxis(mode, platform.scaledWidth, others.flatMap { listOf(it.x, it.right) })
	val y = SnapAxis(mode, platform.scaledHeight, others.flatMap { listOf(it.y, it.bottom) })

	companion object {
		const val GRID_STEP = 4.0

		fun nearestGridLine(coordinate: Double): Double = (coordinate / GRID_STEP).roundToInt() * GRID_STEP
	}
}

internal class SnapAxis(private val mode: SnapMode, private val screenSize: Double, private val edges: List<Double>) {
	private val snappedEdges = ArrayList<Double>()

	val edgeGuides: List<Double>
		get() = snappedEdges

	var centred = false
		private set

	fun place(start: Double, size: Double): Double {
		val inside = keepOnScreen(start, size)
		return when (mode) {
			SnapMode.FREE -> inside
			SnapMode.GRID -> keepOnScreen(alignToGrid(inside, size), size)
			SnapMode.EDGES -> alignToCentre(alignToEdges(inside, size), size)
		}
	}

	fun snapEdge(coordinate: Double, accepts: (Double) -> Boolean = { true }): Double? {
		if (mode != SnapMode.EDGES) return null
		val nearest = edges.minByOrNull { abs(it - coordinate) } ?: return null
		if (abs(nearest - coordinate) >= EDGE_DISTANCE || !accepts(nearest)) return null
		snappedEdges.add(nearest)
		return nearest
	}

	private fun keepOnScreen(start: Double, size: Double) = Maths.clampPosition(start, size, 0.0, screenSize)

	private fun alignToGrid(start: Double, size: Double): Double {
		val end = start + size
		val leading = HudSnapping.nearestGridLine(start) - start
		val trailing = HudSnapping.nearestGridLine(end) - end
		return start + if (abs(leading) <= abs(trailing)) leading else trailing
	}

	private fun alignToEdges(start: Double, size: Double): Double {
		val leading = snapEdge(start) ?: start
		return snapEdge(leading + size)?.let { it - size } ?: leading
	}

	private fun alignToCentre(start: Double, size: Double): Double {
		if (abs(start + size / 2 - screenSize / 2) >= CENTRE_DISTANCE) return start
		centred = true
		return (screenSize - size) / 2
	}

	private companion object {
		const val EDGE_DISTANCE = 2.0
		const val CENTRE_DISTANCE = 3.0
	}
}
