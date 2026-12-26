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
import java.awt.Color

internal class HudEditorDock(private val dragging: () -> Boolean, private val resetLayout: () -> Unit) :
	HudEditorPanel(PADDING, GAP) {
	private enum class Action(val label: String, val glyph: GlyphShape?, val width: Double) {
		MODULES("Modules", GlyphShape.SLIDERS, 70.0),
		SNAP("Snap", GlyphShape.SNAP, 48.0),
		GRID("Grid", GlyphShape.GRID, 46.0),
		RESET("Reset", GlyphShape.RESET, 50.0),
		DONE("Done", null, 48.0),
	}

	private val rise = Animated(0.0, MotionToken.SPRING)

	init {
		bounds = BoundingBox(width = WIDTH, height = HEIGHT)
		layout { childHeight = ChildSize.FILL }
		on<Updated> { moveTo(place()) }
		children(
			backdrop {
				rectangle(0.0, 2.0, WIDTH, HEIGHT, SHADOW, Theme.PANEL_RADIUS)
				rectangle(0.0, 0.0, WIDTH, HEIGHT, colorScheme.surface, Theme.PANEL_RADIUS)
				roundedOutline(0.0, 0.0, WIDTH, HEIGHT, Theme.PANEL_RADIUS, 0.5, colorScheme.border)
			}
		)
		children(Action.entries.map(::button))
	}

	fun slideIn() = rise.play(0.0, 1.0, MotionToken.SPRING, 60L)

	private fun place(): PanelPlace {
		val width = platform.scaledWidth.coerceAtLeast(0.0)
		val height = platform.scaledHeight.coerceAtLeast(0.0)
		val margin = minOf(12.0, width / 20.0, height / 20.0)
		val scale = minOf(1.0, (width - margin * 2) / WIDTH, (height - margin * 2) / HEIGHT)
		val hidden = (1 - rise.value) * (HEIGHT * scale + margin + 4.0)
		return PanelPlace((width - WIDTH * scale) / 2, height - margin - HEIGHT * scale + hidden, scale)
	}

	private fun button(action: Action) =
		CustomWidget().configure {
			bounds.width = action.width
			on<Pressed> {
				it.consume()
				perform(action)
			}
			onRender { drawButton(action, measuredWidth, measuredHeight, hovered && !dragging()) }
		}

	private fun perform(action: Action) {
		when (action) {
			Action.MODULES -> {
				ScreenController.close(screen)
				ScreenController.show(ModCatalogScreen(ModRegistry.findMods<ConfigurableMod>(), false))
			}
			Action.SNAP -> flip(ClientPreferences.hudSnap)
			Action.GRID -> flip(ClientPreferences.hudGrid)
			Action.RESET -> resetLayout()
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
		val on = isOn(action)
		val done = action == Action.DONE
		val fill =
			when {
				done -> if (hovered) DONE_HOVER else colorScheme.accent
				on -> colorScheme.selected
				hovered -> colorScheme.hover
				else -> colorScheme.control
			}
		val ink = if (done) colorScheme.accentInk else if (on) colorScheme.accent else colorScheme.text
		rectangle(0.0, 0.0, width, height, fill, Theme.CONTROL_RADIUS)
		if (on) roundedOutline(0.0, 0.0, width, height, Theme.CONTROL_RADIUS, 0.5, colorScheme.cardOnBorder)
		action.glyph?.let { glyph(it, 7.0, (height - 9.0) / 2, 9.0, ink) }
		drawLabel(action.label, if (action.glyph != null) GLYPH_SPACE else 0.0, width, height, ink)
	}

	private fun Canvas.drawLabel(label: String, left: Double, width: Double, height: Double, ink: Color) {
		val widthFit = (width - left - 6.0) / textWidth(label).coerceAtLeast(1.0)
		val size = minOf(0.85, widthFit, 16.0 / textHeight.coerceAtLeast(1.0))
		val x = if (left > 0.0) left else (width - textWidth(label, size)) / 2
		text(label, x, (height - textHeight * size) / 2, ink, size)
	}

	private companion object {
		const val PADDING = 6.0
		const val GAP = 4.0
		const val HEIGHT = 34.0
		const val GLYPH_SPACE = 20.0
		val WIDTH = Action.entries.sumOf { it.width } + GAP * (Action.entries.size - 1) + PADDING * 2
		val DONE_HOVER = Color(0xcfc3ff)
		val SHADOW = Color(0, 0, 0, 90)
	}
}
