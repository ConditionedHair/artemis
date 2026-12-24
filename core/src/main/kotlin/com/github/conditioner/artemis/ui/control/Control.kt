package com.github.conditioner.artemis.ui.control

import com.github.conditioner.artemis.ui.retained.GlyphShape

data class ControlBox(
	val x: Double,
	val y: Double,
	val width: Double,
	val height: Double,
	val hovered: Boolean,
	val focused: Boolean,
	val pressed: Boolean,
	val enabled: Boolean,
	val opacity: Double = 1.0,
)

enum class ControlRole(vararg keys: String) {
	STANDARD,
	PRIMARY("gui.done", "menu.returnToGame"),
	DANGER("selectWorld.delete", "selectWorld.deleteButton", "selectServer.delete", "selectServer.deleteButton");

	val translationKeys: List<String> = keys.asList()

	companion object {
		fun of(translationKey: String): ControlRole = matching { it == translationKey }

		fun matching(matches: (String) -> Boolean): ControlRole =
			entries.firstOrNull { role -> role.translationKeys.any(matches) } ?: STANDARD
	}
}

enum class KeycapState {
	BOUND,
	LISTENING,
	CONFLICT,
	UNBOUND;

	companion object {
		fun of(listening: Boolean, unbound: Boolean, conflict: Boolean): KeycapState =
			when {
				listening -> LISTENING
				unbound -> UNBOUND
				conflict -> CONFLICT
				else -> BOUND
			}
	}
}

sealed interface Control {
	class Push(
		val label: String,
		val role: ControlRole = ControlRole.STANDARD,
		val trailingInset: Double = 0.0,
		val branded: Boolean = false,
	) : Control

	class Icon(val shape: GlyphShape, val lit: Boolean = false) : Control

	class Switch(val label: String, val on: Boolean) : Control

	class Cycle(val label: String, val value: String, val index: Int, val count: Int) : Control

	class Slider(
		val label: String,
		val value: String,
		val ratio: Double,
		val steps: Int,
		val dragging: Boolean,
	) : Control

	class Keycap(val label: String, val state: KeycapState) : Control

	class Check(val checked: Boolean) : Control

	class Hold(val label: String, val progress: Double) : Control

	class Tab(val label: String, val selected: Boolean) : Control

	object Field : Control
}

object ControlText {
	private val colons = charArrayOf(':', '\uff1a')

	fun split(text: String, name: String? = null): Pair<String, String> {
		if (!name.isNullOrEmpty() && text.startsWith(name)) {
			val rest = text.substring(name.length)
			if (rest.isEmpty() || rest.first().isWhitespace() || rest.first() in colons) {
				return name.trim() to rest.trimStart { it.isWhitespace() || it in colons }.trimEnd()
			}
		}
		val colon = text.indexOfAny(colons)
		if (colon < 0) return text to ""
		return text.substring(0, colon).trim() to text.substring(colon + 1).trim()
	}
}
