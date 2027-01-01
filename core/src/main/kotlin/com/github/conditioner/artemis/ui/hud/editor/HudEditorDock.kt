package com.github.conditioner.artemis.ui.hud.editor

import com.github.conditioner.artemis.client.ArtemisClient.platform
import com.github.conditioner.artemis.client.ClientPreferences
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.callback.CursorExit
import com.github.conditioner.artemis.ui.callback.Pressed
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.CustomWidget
import com.github.conditioner.artemis.ui.layout.ChildSize
import com.github.conditioner.artemis.ui.motion.Animated
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.motion.MotionToken
import com.github.conditioner.artemis.ui.motion.TextChange
import com.github.conditioner.artemis.ui.render.Canvas
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.screen.ModCatalogScreen
import com.github.conditioner.artemis.ui.screen.ScreenController
import com.github.conditioner.artemis.ui.style.Padding
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme
import com.github.conditioner.artemis.util.faded

internal class HudEditorDock(
	private val dragging: () -> Boolean,
	private val resetLayout: () -> Unit,
	private val leave: (then: () -> Unit) -> Unit,
) : HudEditorPanel(PADDING, GAP) {
	private enum class Action(val label: String, val glyph: GlyphShape?, val width: Double) {
		MODULES("Modules", GlyphShape.ROWS, 51.0),
		SNAP("Snap", GlyphShape.SNAP, 36.0),
		GRID("Grid", GlyphShape.GRID, 33.0),
		RESET("Reset", GlyphShape.RESET, 39.0),
		DONE("Done", null, 44.0),
	}

	private var confirmingReset = false

	init {
		bounds = BoundingBox(width = WIDTH, height = HEIGHT)
		style { padding = Padding(PADDING, PADDING, PADDING, LEFT_PADDING) }
		layout { childHeight = ChildSize.FILL }
		on<Updated> {
			moveTo(place())
		}
		children(floatingPanel(WIDTH, HEIGHT))
		children(Action.entries.map(::button))
	}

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
			val lit = Animated(0.0, MotionToken.TOUCH, essential = true)
			val line = Animated(if (isOn(action)) 1.0 else 0.0, MotionToken.LINE)
			val caption = TextChange()
			onRender {
				lit.animateTo(if (hovered && !dragging()) 1.0 else 0.0)
				line.animateTo(if (isOn(action)) 1.0 else 0.0)
				caption.show(caption(action))
				drawButton(action, measuredWidth, measuredHeight, lit.value, line.value, caption)
			}
		}

	private fun perform(action: Action) {
		when (action) {
			Action.MODULES -> leave { ScreenController.show(ModCatalogScreen(ModRegistry.findMods<ConfigurableMod>())) }
			Action.SNAP -> flip(ClientPreferences.hudSnap)
			Action.GRID -> flip(ClientPreferences.hudGrid)
			Action.RESET -> {
				if (confirmingReset) resetLayout()
				confirmingReset = !confirmingReset
			}
			Action.DONE -> leave {}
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

	private fun isConfirming(action: Action) = action == Action.RESET && confirmingReset

	private fun caption(action: Action) = if (isConfirming(action)) "Sure?" else action.label

	private fun Canvas.drawButton(action: Action, width: Double, height: Double, lit: Double, line: Double, caption: TextChange) {
		val textTop = (height - textHeight * Theme.BODY_SIZE) / 2
		if (action == Action.DONE) {
			val fill = Motion.mix(colorScheme.white, colorScheme.silver, lit)
			rectangle(0.0, 0.0, width, height, fill, Theme.CONTROL_RADIUS)
			text(action.label, (width - textWidth(action.label, Theme.BODY_SIZE)) / 2, textTop, colorScheme.onWhite, Theme.BODY_SIZE)
			return
		}
		val switch = action == Action.SNAP || action == Action.GRID
		val ink =
			when {
				isConfirming(action) -> colorScheme.danger
				switch -> Motion.mix(colorScheme.muted, colorScheme.white, maxOf(lit, line))
				else -> Motion.mix(colorScheme.silver, colorScheme.white, lit)
			}
		action.glyph?.let { glyph(it, 0.0, (height - GLYPH_SIZE) / 2, GLYPH_SIZE, ink) }
		text(caption(action), GLYPH_SPACE, textTop + caption.rise, ink.faded(caption.opacity), Theme.BODY_SIZE)
		if (line > 0.0) rectangle(0.0, height - 2.0, width * line, Theme.STROKE, colorScheme.white)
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
