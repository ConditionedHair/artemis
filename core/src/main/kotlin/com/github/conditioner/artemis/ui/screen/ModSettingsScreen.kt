package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Closed
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.ButtonLook
import com.github.conditioner.artemis.ui.component.impl.ConfirmButton
import com.github.conditioner.artemis.ui.component.impl.HudPreview
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Title
import com.github.conditioner.artemis.ui.layout.Align
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.settings.moduleSettings
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

class ModSettingsScreen(private val mod: ConfigurableMod) : MenuScreen() {
	init {
		on<Closed> { ModSettingsStore.save(mod) }
	}

	override fun content(): List<Component<*>> =
		listOfNotNull(
			stage.draw(horizontalLine(Theme.STROKE, HEADER_HEIGHT, PANEL_WIDTH - Theme.STROKE * 2), 60),
			stage.settle(Button(look = ButtonLook.GHOST, glyph = GlyphShape.BACK), 40).configure {
				bounds = BoundingBox(PANE_PADDING, 14.5, 16.0)
				on<Clicked> { closeMenu() }
			},
			stage.settle(Title(mod.displayName), 60).configure { bounds = BoundingBox(TITLE_LEFT, 9.0, TITLE_WIDTH, 20.0) },
			stage.settle(Label(mod.description), 80).configure {
				bounds = BoundingBox(TITLE_LEFT, 31.0, TITLE_WIDTH)
				style {
					fontSize = Theme.SMALL_SIZE
					color = colorScheme.muted
				}
			},
			resetButton(),
			settings(),
			preview(),
		)

	private fun resetButton() =
		stage.settle(Block(), 80).configure {
			bounds = BoundingBox(PANEL_WIDTH - PANE_PADDING - RESET_WIDTH, 14.5, RESET_WIDTH, Theme.CONTROL_HEIGHT)
			layout { align = Align.END }
			children(
				ConfirmButton("Reset", "Reset every setting?") {
					mod.resetOptions()
					ModSettingsStore.save(mod)
				}
			)
		}

	private fun settings(): Component<*> {
		val pane = if (mod is HudMod) PANEL_WIDTH - PREVIEW_WIDTH else PANEL_WIDTH
		return moduleSettings(mod, pane - PANE_PADDING * 2, gutter = 7.0) { row, index -> stage.settle(row, 100L + index.coerceAtMost(10) * 24) }.configure {
			bounds.x = PANE_PADDING
			bounds.y = HEADER_HEIGHT + 10.0
			bounds.height = PANEL_HEIGHT - HEADER_HEIGHT - 11.0
		}
	}

	private fun preview(): Component<*>? {
		if (mod !is HudMod) return null
		return stage.settle(HudPreview(mod), 140).configure {
			val edge = Theme.STROKE
			bounds =
				BoundingBox(PANEL_WIDTH - PREVIEW_WIDTH, HEADER_HEIGHT + edge, PREVIEW_WIDTH - edge, PANEL_HEIGHT - HEADER_HEIGHT - edge * 2)
		}
	}

	private companion object {
		const val PREVIEW_WIDTH = 170.0
		const val TITLE_LEFT = 46.0
		const val TITLE_WIDTH = 330.0
		const val RESET_WIDTH = 110.0
	}
}
