package com.github.conditioner.artemis.ui.hud.editor

import com.github.conditioner.artemis.client.ArtemisClient.platform
import com.github.conditioner.artemis.client.ClientPreferences
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.CustomWidget
import com.github.conditioner.artemis.ui.layout.ChildSize
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.screen.ModCatalogScreen
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.ui.callback.CursorExit
import com.github.conditioner.artemis.ui.style.Padding

internal class HudEditorDock(private val dragging: () -> Boolean, private val resetLayout: () -> Unit) :
	HudEditorPanel(PADDING, GAP) {
	private enum class Action(val label: String, val glyph: GlyphShape?, val width: Double) {
		MODULES("Modules", GlyphShape.ROWS, 51.0),
		SNAP("Snap", GlyphShape.SNAP, 36.0),
		GRID("Grid", GlyphShape.GRID, 33.0),
		RESET("Reset", GlyphShape.RESET, 39.0),
		DONE("Done", null, 44.0),
	}

	private val shown = Animated(0.0, MotionToken.ENTER, essential = true)
	private var confirmingReset = false

	init {
		bounds = BoundingBox(width = WIDTH, height = HEIGHT)
		style { padding = Padding(PADDING, PADDING, PADDING, LEFT_PADDING) }
		layout { childHeight = ChildSize.FILL }
		on<Updated> {
			opacity = shown.value
			moveTo(place())
		}
		children(floatingPanel(WIDTH, HEIGHT))
		children(Action.entries.map(::button))
	}

	fun fadeIn() = shown.play(0.0, 1.0)

	private fun place(): PanelPlace {
		val width = platform.scaledWidth.coerceAtLeast(0.0)
		val height = platform.scaledHeight.coerceAtLeast(0.0)
		val margin = minOf(12.0, width / 20.0, height / 20.0)
		val scale = minOf(1.0, (width - margin * 2) / WIDTH, (height - margin * 2) / HEIGHT)
		return PanelPlace((width - WIDTH * scale) / 2, height - margin - HEIGHT * scale, scale)
	}

	private fun button(action: Action) =
		CustomWidget().configure {
			bounds.width = action.width
			on<Pressed> {
				it.consume()
				perform(action)
			}
			on<CursorExit> { if (action == Action.RESET) confirmingReset = false }
			onRender { drawButton(action, measuredWidth, measuredHeight, hovered && !dragging()) }
		}

	private fun perform(action: Action) {
		when (action) {
			Action.MODULES -> {
				ScreenController.close(screen)
				ScreenController.show(ModCatalogScreen(ModRegistry.findMods<ConfigurableMod>()))
			}
			Action.SNAP -> flip(ClientPreferences.hudSnap)
			Action.GRID -> flip(ClientPreferences.hudGrid)
			Action.RESET -> {
				if (confirmingReset) resetLayout()
				confirmingReset = !confirmingReset
			}
			Action.DONE -> ScreenController.close(screen)
		}
	}

	private fun flip(setting: Setting<Boolean>) {
		setting.value = !setting.value
		ClientPreferences.save()
	}

	private fun isOn(action: Action) =
		when (action) {
			Action.SNAP -> ClientPreferences.hudSnap.value
			Action.GRID -> ClientPreferences.hudGrid.value
			else -> false
		}

	private fun Canvas.drawButton(action: Action, width: Double, height: Double, hovered: Boolean) {
		val textTop = (height - textHeight * Theme.BODY_SIZE) / 2
		if (action == Action.DONE) {
			val fill = if (hovered) colorScheme.silver else colorScheme.white
			rectangle(0.0, 0.0, width, height, fill, Theme.CONTROL_RADIUS)
			text(action.label, (width - textWidth(action.label, Theme.BODY_SIZE)) / 2, textTop, colorScheme.onWhite, Theme.BODY_SIZE)
			return
		}
		val confirming = action == Action.RESET && confirmingReset
		val switch = action == Action.SNAP || action == Action.GRID
		val ink =
			when {
				confirming -> colorScheme.danger
				hovered || isOn(action) -> colorScheme.white
				switch -> colorScheme.muted
				else -> colorScheme.silver
			}
		action.glyph?.let { glyph(it, 0.0, (height - GLYPH_SIZE) / 2, GLYPH_SIZE, ink) }
		text(if (confirming) "Sure?" else action.label, GLYPH_SPACE, textTop, ink, Theme.BODY_SIZE)
		if (isOn(action)) rectangle(0.0, height - 2.0, width, Theme.STROKE, colorScheme.white)
	}

	private companion object {
		const val PADDING = 5.0
		const val LEFT_PADDING = 12.0
		const val GAP = 14.0
		const val HEIGHT = 31.0
		const val GLYPH_SIZE = 9.0
		const val GLYPH_SPACE = 13.5
		val WIDTH = Action.entries.sumOf { it.width } + GAP * (Action.entries.size - 1) + PADDING + LEFT_PADDING
	}
}
