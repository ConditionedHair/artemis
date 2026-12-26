package com.github.conditioner.artemis.ui.layout

class LayoutProperties {
	var direction = Direction.HORIZONTAL
	var align = Align.START
	var justify = Justify.START
	var gap = Gap()
	var childWidth = ChildSize.FIXED
	var childHeight = ChildSize.FIXED
}

data class Gap(val x: Double = 0.0, val y: Double = 0.0) {
	constructor(both: Double) : this(both, both)
}

enum class ChildSize {
	FIXED,
	FILL,
}

enum class Direction(val isHorizontal: Boolean, val isReverse: Boolean) {
	HORIZONTAL(true, false),
	VERTICAL(false, false),
	HORIZONTAL_REVERSE(true, true),
	VERTICAL_REVERSE(false, true),
}

enum class Align(internal val share: Double) {
	START(0.0),
	CENTER(0.5),
	END(1.0),
}

enum class Justify(internal val share: Double) {
	START(0.0),
	CENTER(0.5),
	END(1.0),
}
