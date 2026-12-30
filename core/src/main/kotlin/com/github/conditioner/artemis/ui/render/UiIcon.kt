package com.github.conditioner.artemis.ui.render

import com.github.conditioner.artemis.util.ImageResources

enum class UiIcon {
	MODULES_GRID,
	ARMOR,
	CHAT,
	CPS,
	FOV,
	FPS,
	FREELOOK,
	GPS,
	INVENTORY,
	ITEM_PHYSICS,
	KEYSTROKES,
	MOUSE_STROKES,
	NAMETAGS,
	OLD_ANIMATIONS,
	PING,
	POTIONS,
	REACH,
	RESOURCE_PACK,
	SKIN_LAYERS,
	TOGGLE_SPRINT,
	WAYPOINTS,
	WINDOWED_FULLSCREEN;

	fun draw(renderer: GuiRenderer, x: Double, y: Double, width: Double, height: Double, alpha: Double = 1.0) {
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
			alpha,
		)
	}

	companion object {
		const val RESOURCE = "module-icons.png"
		const val CELL_SIZE = 96.0

		fun forModule(id: String): UiIcon =
			when (id) {
				"Armor" -> ARMOR
				"Chat" -> CHAT
				"CPS" -> CPS
				"FOVModifier" -> FOV
				"FPS" -> FPS
				"Freelook" -> FREELOOK
				"Coordinates" -> GPS
				"Inventory" -> INVENTORY
				"ItemPhysics" -> ITEM_PHYSICS
				"Keystrokes" -> KEYSTROKES
				"MouseStrokes" -> MOUSE_STROKES
				"Nametags" -> NAMETAGS
				"OldAnimations" -> OLD_ANIMATIONS
				"Ping" -> PING
				"Potions" -> POTIONS
				"Reach" -> REACH
				"ResourcePack" -> RESOURCE_PACK
				"SkinLayers" -> SKIN_LAYERS
				"ToggleSprintSneak" -> TOGGLE_SPRINT
				"Waypoints" -> WAYPOINTS
				"WindowedFullscreen" -> WINDOWED_FULLSCREEN
				else -> MODULES_GRID
			}
	}
}
