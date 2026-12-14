package com.github.conditioner.artemis.injection.inject

annotation class At(
	val value: String,
	val target: String = "",
	val shift: Shift = Shift.NULL,
	val ordinal: Int = -1,
) {
	enum class Shift { BEFORE, AFTER, NULL }
}
