package com.github.conditioner.artemis.ui.hud

enum class TagPosition {
	BEFORE,
	AFTER,
	NONE,
}

class HudTag(val before: String, val after: String) {
	fun join(position: TagPosition, value: String): String =
		when (position) {
			TagPosition.BEFORE -> before + value
			TagPosition.AFTER -> value + after
			TagPosition.NONE -> value
		}

	fun example(position: TagPosition, value: String): String =
		if (position == TagPosition.NONE) "Value only" else join(position, value)
}
