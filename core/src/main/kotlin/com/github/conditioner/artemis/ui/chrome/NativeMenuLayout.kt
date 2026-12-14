package com.github.conditioner.artemis.ui.chrome

import kotlin.math.floor

/** Integer geometry used for both painting and native hit tests. */
object NativeMenuLayout {
	data class Placement(val index: Int, val x: Int, val y: Int, val width: Int, val height: Int)
	data class Layout(val center: Double, val top: Double, val scale: Double, val buttons: List<Placement>, val primaryCount: Int, val warningHeight: Double)

	/** [utility] contains button indices in display order. Other buttons keep input order. */
	fun arrange(width: Int, height: Int, buttonCount: Int, utility: List<Int>, warningHeight: Double): Layout {
		val primary = (0 until buttonCount).filterNot { it in utility }
		val extraRows = (primary.size - 3).coerceAtLeast(0) * 44.0
		val scalableHeight = 320.0 + extraRows
		val margin = minOf(20.0, height * 0.05)
		val scale = minOf(1.0, (width - minOf(24.0, width * 0.06)) / 600, (height - margin - warningHeight) / scalableHeight).coerceAtLeast(0.01)
		val center = width / 2.0
		val top = (height - scalableHeight * scale - warningHeight) / 2
		fun placement(index: Int, x: Double, y: Double, w: Double, h: Double = 36.0) =
			Placement(index, floor(center + (x - 300) * scale).toInt(), floor(top + y * scale + warningHeight).toInt(), (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
		val buttons = primary.mapIndexed { row, index -> placement(index, 332.0, 90.0 + row * 44, 236.0) } +
			utility.mapIndexed { column, index ->
				placement(index, 580.0 - (utility.size - column) * 44, 266.0 + extraRows, 32.0, 32.0)
			}
		return Layout(center, top, scale, buttons, primary.size, warningHeight)
	}
}
