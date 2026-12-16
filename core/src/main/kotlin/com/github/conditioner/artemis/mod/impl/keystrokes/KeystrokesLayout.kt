package com.github.conditioner.artemis.mod.impl.keystrokes

/** Geometry is independent of input and rendering so settings and HUD bounds stay in sync. */
internal object KeystrokesLayout {
	private const val KEY_SIZE = 16.0

	/** [settingKey] names the row's visibility toggle in the settings file. */
	enum class Row(val title: String, val settingKey: String) {
		MOVEMENT("Movement", "movement"),
		SPACEBAR("Spacebar", "spacebar"),
		MOUSE("Mouse", "mouse"),
		SPRINT("Sprint", "sprint"),
		SNEAK("Sneak", "sneak"),
	}

	data class Tile(
		val key: KeyBindingAccess.Keybind,
		val x: Double,
		val y: Double,
		val width: Double,
		val height: Double,
	)

	fun order(value: String): List<Row> =
		(value.split(',').mapNotNull { name -> Row.entries.find { it.name == name } } +
			Row.entries.toTypedArray())
			.distinct()

	fun tiles(rows: List<Row>, gap: Double, spaceHeight: Double): List<Tile> = buildList {
		val width = KEY_SIZE * 3 + gap * 2
		var y = 0.0
		fun tile(key: KeyBindingAccess.Keybind, x: Double, w: Double, h: Double = KEY_SIZE) {
			add(Tile(key, x, y, w, h))
		}
		for (row in rows) {
			when (row) {
				Row.MOVEMENT -> {
					tile(KeyBindingAccess.Keybind.FORWARD, KEY_SIZE + gap, KEY_SIZE)
					y += KEY_SIZE + gap
					tile(KeyBindingAccess.Keybind.LEFT, 0.0, KEY_SIZE)
					tile(KeyBindingAccess.Keybind.BACK, KEY_SIZE + gap, KEY_SIZE)
					tile(KeyBindingAccess.Keybind.RIGHT, (KEY_SIZE + gap) * 2, KEY_SIZE)
				}
				Row.SPACEBAR -> tile(KeyBindingAccess.Keybind.JUMP, 0.0, width, spaceHeight)
				Row.MOUSE -> {
					val half = (width - gap) / 2
					tile(KeyBindingAccess.Keybind.ATTACK, 0.0, half)
					tile(KeyBindingAccess.Keybind.USE, half + gap, half)
				}
				Row.SPRINT -> tile(KeyBindingAccess.Keybind.SPRINT, 0.0, width)
				Row.SNEAK -> tile(KeyBindingAccess.Keybind.SNEAK, 0.0, width)
			}
			y += (if (row == Row.SPACEBAR) spaceHeight else KEY_SIZE) + gap
		}
	}
}

internal class KeyFade {
	var background = 0.0
		private set

	var text = 0.0
		private set

	private var lastNanos: Long? = null

	fun update(
		pressed: Boolean,
		now: Long,
		bgIn: Double,
		bgOut: Double,
		textIn: Double,
		textOut: Double,
	) {
		val elapsed = lastNanos?.let { (now - it).coerceAtLeast(0) / 1_000_000.0 } ?: 0.0
		lastNanos = now
		background = step(background, pressed, elapsed, if (pressed) bgIn else bgOut)
		text = step(text, pressed, elapsed, if (pressed) textIn else textOut)
	}

	companion object {
		fun step(current: Double, pressed: Boolean, elapsed: Double, duration: Double): Double {
			if (duration <= 0.0) return if (pressed) 1.0 else 0.0
			val delta = elapsed.coerceAtLeast(0.0) / duration
			return (current + if (pressed) delta else -delta).coerceIn(0.0, 1.0)
		}
	}
}
