package com.github.conditioner.artemis.ui.render

import com.github.conditioner.artemis.util.ImageResources

enum class UiIcon {
	MODULES_GRID,
	ARTEMIS_BOW,
	HUD_FRAME,
	ARMOR,
	CPS,
	FOV,
	FPS,
	GPS,
	ITEM_PHYSICS,
	KEYSTROKES,
	OLD_ANIMATIONS,
	CHAT,
	PING,
	POTIONS,
	REACH,
	TOGGLE_SPRINT,
	MOUSE_DELAY_FIX,
	WINDOWED_FULLSCREEN,
	SETTINGS,
	MOUSE_STROKES;

	fun draw(renderer: GuiRenderer, x: Double, y: Double, width: Double, height: Double) {
		renderer.drawImage(
			ImageResources.texture(RESOURCE, CELL_SIZE / width),
			x,
			y,
			width,
			height,
			ordinal * CELL_SIZE,
			0.0,
			CELL_SIZE,
			CELL_SIZE,
			entries.size * CELL_SIZE,
			CELL_SIZE,
		)
	}

	companion object {
		const val RESOURCE = "module-icons.png"
		const val CELL_SIZE = 96.0

		fun forModule(id: String): UiIcon =
			when (id) {
				"Armor" -> ARMOR
				"CPS" -> CPS
				"FOVModifier", "Freelook" -> FOV
				"FPS" -> FPS
				"Coordinates", "Waypoints" -> GPS
				"ItemPhysics" -> ITEM_PHYSICS
				"Keystrokes" -> KEYSTROKES
				"OldAnimations" -> OLD_ANIMATIONS
				"Chat" -> CHAT
				"Ping" -> PING
				"Potions" -> POTIONS
				"Reach" -> REACH
				"ToggleSprintSneak" -> TOGGLE_SPRINT
				"MouseDelayFix" -> MOUSE_DELAY_FIX
				"MouseStrokes" -> MOUSE_STROKES
				"WindowedFullscreen" -> WINDOWED_FULLSCREEN
				else -> MODULES_GRID
			}
	}
}
