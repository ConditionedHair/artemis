package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Scroll
import com.github.conditioner.artemis.ui.component.impl.TextField
import com.github.conditioner.artemis.ui.layout.Align
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.motion.Entrance
import com.github.conditioner.artemis.ui.motion.Stage
import com.github.conditioner.artemis.ui.render.GlyphShape
import com.github.conditioner.artemis.ui.screen.MenuScreen
import com.github.conditioner.artemis.ui.screen.MenuScreen.Companion.PANEL_HEIGHT
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.style.Padding
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

internal class ModulePane(
	private val mods: List<ConfigurableMod>,
	selected: () -> ConfigurableMod,
	select: (ConfigurableMod) -> Unit,
	stage: Stage,
	search: (String) -> Unit,
) : ComponentWithChildren<ComponentStyles>() {
	private val rows = mods.map { mod -> ModuleRow(mod, WIDTH) { selected() == mod }.configure { on<Clicked> { select(mod) } } }
	private val entrances = rows.associateWith { Entrance(it) }
	private val empty = emptyMessage()
	private val emptyEntrance = Entrance(empty)
	private var category: ModCategory? = null

	private val list =
		Scroll(gutter = -2.0).configure {
			bounds = BoundingBox(0.0, HEADER, WIDTH, PANEL_HEIGHT - HEADER - Theme.STROKE)
			children(
				Block().configure {
					layout { direction = Direction.VERTICAL }
					bounds.width = WIDTH
					children(rows)
				},
				empty,
			)
		}

	init {
		stage.cue { cascade(rows.filter { it.visible }, 120) }
		layout = StackLayout()
		bounds = BoundingBox(width = WIDTH, height = PANEL_HEIGHT)
		children(
			stage.settle(TextField(placeholder = "Find a module", glyph = GlyphShape.SEARCH), 100).configure {
				bounds = BoundingBox(PADDING, 9.0, WIDTH - PADDING * 2)
				onChange { search(it.trim()) }
			},
			stage.settle(Label(), 120).configure {
				bounds = BoundingBox(PADDING, 35.5)
				style {
					fontSize = Theme.SMALL_SIZE
					color = colorScheme.muted
				}
				on<Updated> { text = "${mods.count { it.enabled.value }} of ${mods.size} on" }
			},
			stage.draw(MenuScreen.horizontalLine(0.0, HEADER - Theme.STROKE, WIDTH), 140),
			list,
		)
	}

	fun show(filter: CatalogFilter) {
		val before = rows.filter { it.visible }.toSet()
		rows.forEach { it.visible = filter.matches(it.mod) }
		val after = rows.filter { it.visible }
		cascade(if (filter.category == category) after - before else after)
		category = filter.category
		if (after.isEmpty() && !empty.visible) emptyEntrance.play()
		empty.visible = after.isEmpty()
		list.toTop()
	}

	private fun cascade(arriving: List<ModuleRow>, delayMillis: Long = 0) =
		arriving.forEachIndexed { index, row ->
			entrances.getValue(row).play(delayMillis + index.coerceAtMost(LAST_STEP) * STEP_MILLIS)
		}

	private fun emptyMessage() =
		Block().configure {
			bounds.width = WIDTH
			visible = false
			layout {
				direction = Direction.VERTICAL
				align = Align.CENTER
				gap = Gap(2.0)
			}
			style { padding = Padding(top = 24.0) }
			children(
				Label("No modules match").configure { style { fontSize = Theme.BODY_SIZE } },
				Label("Try another name or clear the search.").configure {
					style {
						fontSize = Theme.SMALL_SIZE
						color = colorScheme.muted
					}
				},
			)
		}

	companion object {
		const val WIDTH = 178.0
		private const val STEP_MILLIS = 16L
		private const val LAST_STEP = 10
		private const val PADDING = 12.0
		private const val HEADER = 52.5
	}
}
