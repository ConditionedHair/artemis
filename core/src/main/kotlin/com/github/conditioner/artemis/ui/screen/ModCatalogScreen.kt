package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.callback.Closed
import com.github.conditioner.artemis.ui.callback.Opened
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.layout.StackLayout
import com.github.conditioner.artemis.ui.screen.catalog.CatalogDensity
import com.github.conditioner.artemis.ui.screen.catalog.CatalogFilter
import com.github.conditioner.artemis.ui.screen.catalog.CatalogHeader
import com.github.conditioner.artemis.ui.screen.catalog.CatalogRail
import com.github.conditioner.artemis.ui.screen.catalog.ModuleList

class ModCatalogScreen(
	private val mods: List<ConfigurableMod>,
	skipAnimation: Boolean,
) : MenuScreen(skipAnimation) {
	private var filter = CatalogFilter()
		set(value) {
			field = value
			refresh()
		}

	private val rail = CatalogRail(mods, { filter.category }, { filter = filter.copy(category = it) }, ::editLayout)
	private val header =
		CatalogHeader(
			mods,
			MAIN_WIDTH,
			{ filter.category },
			{ filter = filter.copy(query = it) },
			::changeDensity,
			::closeMenu,
		)
	private val list = ModuleList(mods, MAIN_WIDTH - 28.0 - 6.0, ::openSettings)

	init {
		on<Opened> {
			rail.replayMark()
			refresh()
		}
		on<Closed> { mods.forEach(ModSettingsStore::save) }
	}

	override fun content(): List<Component<*>> = listOf(rail, main())

	private fun main() =
		Block(StackLayout()).configure {
			bounds = BoundingBox(x = RAIL_WIDTH, width = MAIN_WIDTH, height = PANEL_HEIGHT)
			children(
				header,
				list.view.configure {
					bounds.x = 14.0
					bounds.y = 54.0
					bounds.height = PANEL_HEIGHT - 64.0
				},
			)
		}

	private fun refresh() = list.show(filter, CatalogDensity.current)

	private fun changeDensity(density: CatalogDensity) {
		CatalogDensity.current = density
		refresh()
	}

	private fun editLayout() = animateClose {
		ScreenController.show(HudEditorScreen(ModRegistry.findMods<HudMod>()))
	}

	private fun openSettings(mod: ConfigurableMod) {
		ScreenController.close(this)
		ScreenController.show(
			ModSettingsScreen(mod, true) {
				arriveBy(Entrance.POP)
				ScreenController.show(this)
			}
		)
	}

	private companion object {
		const val MAIN_WIDTH = PANEL_WIDTH - RAIL_WIDTH
	}
}
