package com.github.conditioner.artemis.ui.hud.editor

import com.github.conditioner.artemis.client.ArtemisClient.platform
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.CustomWidget
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.screen.ModSettingsScreen
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.faded

internal class HudEditorToolbar(
	private val selected: () -> HudMod?,
	private val dragging: () -> Boolean,
	private val motion: SelectionMotion,
	private val presence: () -> Double,
) : HudEditorPanel(PADDING, GAP) {
	private enum class Action(val icon: EditorIcon) {
		SETTINGS(EditorIcon.SETTINGS),
		LOCK(EditorIcon.UNLOCKED),
		REMOVE(EditorIcon.REMOVE),
	}

	init {
		on<Updated> {
			val mod = motion.mod
			enabled = selected() != null
			opacity = motion.opacity * presence()
			offsetY = -motion.rise
			if (mod == null) visible = false else moveTo(placeNear(mod.box()))
		}
		children(floatingPanel(WIDTH, HEIGHT))
		children(Action.entries.map(::button))
	}

	private fun button(action: Action) =
		CustomWidget().configure {
			bounds = BoundingBox(width = BUTTON_SIZE, height = BUTTON_SIZE)
			on<Pressed> {
				it.consume()
				selected()?.let { mod -> perform(action, mod) }
			}
			val lit = Animated(0.0, MotionToken.TOUCH, essential = true)
			onRender {
				lit.animateTo(if (hovered && !dragging()) 1.0 else 0.0)
				rectangle(0.0, 0.0, BUTTON_SIZE, BUTTON_SIZE, colorScheme.raised.faded(lit.value), Theme.CONTROL_RADIUS)
				val locked = action == Action.LOCK && selected()?.locked?.value == true
				editorIcon(if (locked) EditorIcon.LOCKED else action.icon, 2.5, 2.5, 11.0)
			}
		}

	private fun perform(action: Action, mod: HudMod) {
		when (action) {
			Action.SETTINGS -> {
				ScreenController.show(ModSettingsScreen(mod))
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
		val below = box.bottom + MARGIN + if (box.chipFitsAbove) 0.0 else HudBox.CHIP_SPACE
		val above = box.y - MARGIN - height - if (box.chipFitsAbove) HudBox.CHIP_SPACE else 0.0
		val y = if (below + HEIGHT * scale <= screenHeight) below else above
		return PanelPlace(
			(box.x + (box.width - width) / 2).coerceIn(0.0, (screenWidth - width).coerceAtLeast(0.0)),
			y.coerceIn(0.0, (screenHeight - height).coerceAtLeast(0.0)),
			scale,
		)
	}

	private companion object {
		const val BUTTON_SIZE = 16.0
		const val GAP = 2.0
		const val PADDING = 2.0
		const val MARGIN = HudBox.FRAME + 6.0
		const val HEIGHT = BUTTON_SIZE + PADDING * 2
		val WIDTH = BUTTON_SIZE * Action.entries.size + GAP * (Action.entries.size - 1) + PADDING * 2
	}
}
