package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.ButtonLook
import com.github.conditioner.artemis.ui.component.impl.ConfirmButton
import com.github.conditioner.artemis.ui.component.impl.HudPreview
import com.github.conditioner.artemis.ui.component.impl.Paragraph
import com.github.conditioner.artemis.ui.component.impl.Title
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.layout.Justify
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.screen.MenuScreen
import com.github.conditioner.artemis.ui.screen.MenuScreen.Companion.PANEL_HEIGHT
import com.github.conditioner.artemis.ui.screen.MenuScreen.Companion.PANE_PADDING
import com.github.conditioner.artemis.ui.settings.moduleSettings
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme

internal class ModuleDetail(private val selected: () -> ConfigurableMod, private val close: () -> Unit) :
	ComponentWithChildren<ComponentStyles>() {
	private var shown: ConfigurableMod? = null

	init {
		layout = StackLayout()
		bounds = BoundingBox(width = WIDTH, height = PANEL_HEIGHT)
		on<Updated> { if (shown != selected()) show(selected()) }
	}

	private fun show(mod: ConfigurableMod) {
		shown?.let(ModSettingsStore::save)
		shown = mod
		children.toList().forEach(::removeChild)
		children(
			body(mod),
			MenuScreen.horizontalLine(Theme.STROKE, FOOTER_TOP, WIDTH - Theme.STROKE * 2),
			ConfirmButton("Reset to defaults", "Reset every setting?", GlyphShape.RESET) { reset(mod) }.configure {
				bounds = BoundingBox(PANE_PADDING, FOOTER_TOP + Theme.STROKE)
			},
		)
	}

	private fun reset(mod: ConfigurableMod) {
		mod.resetOptions()
		ModSettingsStore.save(mod)
	}

	private fun body(mod: ConfigurableMod) =
		Block().configure {
			bounds = BoundingBox(PANE_PADDING, 14.0, INSIDE, FOOTER_TOP - 14.0)
			layout {
				direction = Direction.VERTICAL
				gap = Gap(8.0)
			}
			children(heading(mod))
			if (mod is HudMod) child(HudPreview(mod).configure { bounds = BoundingBox(width = INSIDE, height = PREVIEW_HEIGHT) })
			child(moduleSettings(mod, INSIDE, gutter = 7.0).configure { fillHeight = true })
		}

	private fun heading(mod: ConfigurableMod) =
		Block().configure {
			bounds.width = INSIDE
			layout {
				direction = Direction.VERTICAL
				gap = Gap(3.0)
			}
			children(
				titleRow(mod),
				Paragraph(mod.description, 2).configure {
					bounds.width = INSIDE
					style { fontSize = Theme.SMALL_SIZE }
				},
			)
		}

	private fun titleRow(mod: ConfigurableMod) =
		Block().configure {
			bounds = BoundingBox(width = INSIDE, height = 20.0)
			layout {
				justify = Justify.CENTER
				gap = Gap(8.0)
			}
			children(
				Title(mod.displayName).configure {
					fillWidth = true
					bounds.height = 20.0
				},
				Toggle(mod.enabled.value).configure {
					onChange { mod.enabled.value = it }
					on<Updated> { checked = mod.enabled.value }
				},
				Button(look = ButtonLook.GHOST, glyph = GlyphShape.CLOSE).configure {
					bounds = BoundingBox(width = 14.0, height = 16.0)
					on<Clicked> { close() }
				},
			)
		}

	private companion object {
		const val WIDTH = 238.0
		const val INSIDE = WIDTH - PANE_PADDING * 2
		const val PREVIEW_HEIGHT = 98.0
		const val FOOTER_TOP = PANEL_HEIGHT - 22.5
	}
}
