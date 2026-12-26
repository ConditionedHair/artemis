package com.github.conditioner.artemis.ui.hud.editor

import com.github.conditioner.artemis.client.ArtemisClient.platform
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.CustomWidget
import com.github.conditioner.artemis.ui.screen.ModSettingsScreen
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.theme.colorScheme

internal class HudEditorToolbar(private val selected: () -> HudMod?, private val dragging: () -> Boolean) :
	HudEditorPanel(PADDING, GAP) {
	private enum class Action(val icon: EditorIcon) {
		SETTINGS(EditorIcon.SETTINGS),
		REMOVE(EditorIcon.REMOVE),
		LOCK(EditorIcon.UNLOCKED),
	}

	init {
		on<Updated> {
			val mod = selected()
			if (mod == null) visible = false else moveTo(placeNear(mod.box()))
		}
		children(backdrop { rectangle(0.0, 0.0, WIDTH, HEIGHT, colorScheme.surface, 4.0) })
		children(Action.entries.map(::button))
	}

	private fun button(action: Action) =
		CustomWidget().configure {
			bounds = BoundingBox(width = BUTTON_SIZE, height = BUTTON_SIZE)
			on<Pressed> {
				it.consume()
				selected()?.let { mod -> perform(action, mod) }
			}
			onRender {
				if (hovered && !dragging()) rectangle(0.0, 0.0, BUTTON_SIZE, BUTTON_SIZE, colorScheme.hover, 2.0)
				val locked = action == Action.LOCK && selected()?.locked?.value == true
				editorIcon(if (locked) EditorIcon.LOCKED else action.icon, 1.5, 1.5, 9.0)
			}
		}

	private fun perform(action: Action, mod: HudMod) {
		when (action) {
			Action.SETTINGS -> {
				ScreenController.show(ModSettingsScreen(mod, true) {})
				return
			}
			Action.REMOVE -> mod.enabled.value = false
			Action.LOCK -> mod.locked.value = !mod.locked.value
		}
		ModSettingsStore.save(mod)
	}

	private fun placeNear(box: HudBox): PanelPlace {
		val screenWidth = platform.scaledWidth
		val screenHeight = platform.scaledHeight
		val scale = minOf(1.0, screenWidth.coerceAtLeast(0.0) / WIDTH, screenHeight.coerceAtLeast(0.0) / HEIGHT)
		val width = WIDTH * scale
		val height = HEIGHT * scale
		val below = box.bottom + MARGIN
		val y = if (below + HEIGHT * scale <= screenHeight) below else box.y - height - MARGIN
		return PanelPlace(
			(box.x + (box.width - width) / 2).coerceIn(0.0, (screenWidth - width).coerceAtLeast(0.0)),
			y.coerceIn(0.0, (screenHeight - height).coerceAtLeast(0.0)),
			scale,
		)
	}

	private companion object {
		const val BUTTON_SIZE = 12.0
		const val GAP = 2.0
		const val PADDING = 2.0
		const val MARGIN = 4.0
		const val HEIGHT = BUTTON_SIZE + PADDING * 2
		val WIDTH = BUTTON_SIZE * Action.entries.size + GAP * (Action.entries.size - 1) + PADDING * 2
	}
}
