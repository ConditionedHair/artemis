package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.client.ClientPreferences
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.callback.Clicked
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.ArtemisMark
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Button
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Toggle
import com.github.conditioner.artemis.ui.component.impl.Wordmark
import com.github.conditioner.artemis.ui.layout.ChildSize
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.layout.Gap
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.render.MoonshotMark
import com.github.conditioner.artemis.ui.screen.MenuScreen.Companion.PANEL_HEIGHT
import com.github.conditioner.artemis.ui.screen.RAIL_WIDTH
import com.github.conditioner.artemis.ui.screen.RailItem
import com.github.conditioner.artemis.ui.screen.railBackground
import com.github.conditioner.artemis.ui.style.ComponentStyles
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

internal class CatalogRail(
	private val mods: List<ConfigurableMod>,
	private val category: () -> ModCategory?,
	private val choose: (ModCategory?) -> Unit,
	editLayout: () -> Unit,
) : ComponentWithChildren<ComponentStyles>() {
	private val mark = ArtemisMark(16.0, MoonshotMark.MENU_TIME_SCALE).configure { bounds = BoundingBox(12.0, 12.0) }

	init {
		layout = StackLayout()
		bounds = BoundingBox(width = RAIL_WIDTH + Theme.STROKE, height = PANEL_HEIGHT)
		children(
			*railBackground(),
			mark,
			Wordmark().configure { bounds = BoundingBox(33.0, 14.0) },
			categories(),
			*switch("Reduce motion", PANEL_HEIGHT - 60.0, ClientPreferences.reduceMotion, ClientPreferences::setReduceMotion),
			Button("Edit HUD layout").configure {
				bounds = BoundingBox(8.0, PANEL_HEIGHT - 34.0, RAIL_WIDTH - 16.0, 24.0)
				primary()
				on<Updated> { visible = ArtemisClient.platform.player != null }
				on<Clicked> { editLayout() }
			},
		)
	}

	fun replayMark() = mark.replay()

	private fun categories() =
		Block().configure {
			bounds = BoundingBox(8.0, 40.0, RAIL_WIDTH - 16.0)
			layout {
				direction = Direction.VERTICAL
				gap = Gap(2.0)
				childWidth = ChildSize.FILL
			}
			children((listOf<ModCategory?>(null) + ModCategory.entries).map(::categoryItem))
		}

	private fun categoryItem(entry: ModCategory?) =
		RailItem(entry?.label ?: "All") { mods.count(CatalogFilter(entry)::matches) }.configure {
			bounds.height = 20.0
			on<Updated> { selected = category() == entry }
			on<Clicked> { choose(entry) }
		}

	private fun switch(label: String, top: Double, setting: Setting<Boolean>, change: (Boolean) -> Unit) =
		arrayOf(
			Label(label).configure {
				bounds = BoundingBox(12.0, top + 5.0)
				style {
					fontSize = 0.72
					color = colorScheme.muted
				}
			},
			Toggle(setting.value).configure {
				bounds = BoundingBox(RAIL_WIDTH - 8.0 - 24.0, top, 24.0, 16.0)
				onChange(change)
				on<Updated> { checked = setting.value }
			},
		)
}
