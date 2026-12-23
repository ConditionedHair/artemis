package com.github.conditioner.artemis.ui.control

data class Area(val x: Double, val y: Double, val width: Double, val height: Double) {
	constructor(x: Int, y: Int, width: Int, height: Int) :
		this(x.toDouble(), y.toDouble(), width.toDouble(), height.toDouble())

	fun contains(pointX: Double, pointY: Double): Boolean =
		pointX >= x && pointX < x + width && pointY >= y && pointY < y + height
}

object RowLayout {
	const val RESERVED = 29

	private const val PLAY_SIZE = 20.0
	private const val PLAY_INSET = 7.0

	fun play(row: Area): Area =
		Area(row.x + row.width - PLAY_INSET - PLAY_SIZE, row.y + (row.height - PLAY_SIZE) / 2, PLAY_SIZE, PLAY_SIZE)

	fun playClicked(row: Area, list: Area, x: Double, y: Double): Boolean =
		list.contains(x, y) && play(row).contains(x, y)
}
