package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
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
import com.github.conditioner.artemis.ui.motion.Entrance
import com.github.conditioner.artemis.ui.motion.Stage
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.screen.MenuScreen
import com.github.conditioner.artemis.ui.screen.MenuScreen.Companion.PANEL_HEIGHT
import com.github.conditioner.artemis.ui.screen.MenuScreen.Companion.PANE_PADDING
import com.github.conditioner.artemis.ui.settings.moduleSettings
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme

internal class ModuleDetail(
	private val selected: () -> ConfigurableMod,
	private val order: (ConfigurableMod) -> Int,
	private val close: () -> Unit,
	stage: Stage,
) : ComponentWithChildren<ComponentStyles>() {
	private val footerLine = stage.draw(MenuScreen.horizontalLine(Theme.STROKE, FOOTER_TOP, WIDTH - Theme.STROKE * 2), 200)
	private var shift = Entrance.RISE
	private var leadMillis = OPENING_MILLIS
	private var shown: ConfigurableMod? = null

	init {
		layout = StackLayout()
		bounds = BoundingBox(width = WIDTH, height = PANEL_HEIGHT)
		on<Updated> { if (shown != selected()) show(selected()) }
	}

	private fun show(mod: ConfigurableMod) {
		shown?.let {
			ModSettingsStore.save(it)
			shift = if (order(mod) > order(it)) DISTANCE else -DISTANCE
			leadMillis = 0L
		}
		shown = mod
		children.toList().forEach(::removeChild)
		children(
			body(mod),
			footerLine,
			opening(ConfirmButton("Reset to defaults", "Reset every setting?", GlyphShape.RESET) { reset(mod) }, 120).configure {
				bounds = BoundingBox(PANE_PADDING, FOOTER_TOP + Theme.STROKE)
			},
		)
	}

	private fun <C : Component<*>> arriving(component: C, delayMillis: Long): C {
		Entrance(component, fromY = shift).play(leadMillis + delayMillis)
		return component
	}

	private fun <C : Component<*>> opening(component: C, delayMillis: Long): C =
		if (leadMillis > 0L) arriving(component, delayMillis) else component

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
			if (mod is HudMod) child(arriving(HudPreview(mod), 40).configure { bounds = BoundingBox(width = INSIDE, height = PREVIEW_HEIGHT) })
			child(moduleSettings(mod, INSIDE, gutter = 7.0) { row, index -> arriving(row, 80L + index.coerceAtMost(LAST_STEP) * STEP_MILLIS) }.configure { fillHeight = true })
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
				arriving(Paragraph(mod.description, 2), 20).configure {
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
				arriving(Title(mod.displayName), 0).configure {
					fillWidth = true
					bounds.height = 20.0
				},
				opening(Toggle(mod.enabled.value), 20).configure {
					onChange { mod.enabled.value = it }
					on<Updated> { checked = mod.enabled.value }
				},
				opening(Button(look = ButtonLook.GHOST, glyph = GlyphShape.CLOSE), 20).configure {
					bounds = BoundingBox(width = 14.0, height = 16.0)
					on<Clicked> { close() }
				},
			)
		}

	private companion object {
		const val OPENING_MILLIS = 120L
		const val STEP_MILLIS = 24L
		const val LAST_STEP = 10
		const val DISTANCE = 5.0
		const val WIDTH = 238.0
		const val INSIDE = WIDTH - PANE_PADDING * 2
		const val PREVIEW_HEIGHT = 98.0
		const val FOOTER_TOP = PANEL_HEIGHT - 22.5
	}
}
