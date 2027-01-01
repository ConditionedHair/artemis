package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.callback.Closed
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.screen.catalog.CatalogFilter
import com.github.conditioner.artemis.ui.screen.catalog.CatalogRail
import com.github.conditioner.artemis.ui.screen.catalog.ModuleDetail
import com.github.conditioner.artemis.ui.screen.catalog.ModulePane

class ModCatalogScreen(private val mods: List<ConfigurableMod>) : MenuScreen() {
	private var selected = mods.first()
	private var filter = CatalogFilter()
		set(value) {
			field = value
			modules.show(value)
		}

	private val rail = CatalogRail(mods, { filter.category }, { filter = filter.copy(category = it) }, ::editHud, stage)
	private val modules = ModulePane(mods, { selected }, { selected = it }, stage) { filter = filter.copy(query = it) }
	private val detail = ModuleDetail({ selected }, mods::indexOf, ::closeMenu, stage)

	init {
		on<Closed> { mods.forEach(ModSettingsStore::save) }
	}

	override fun content(): List<Component<*>> =
		listOf(
			rail,
			modules.configure { bounds.x = CatalogRail.WIDTH },
			stage.draw(verticalLine(DETAIL_LEFT, 0.0, PANEL_HEIGHT), 90),
			detail.configure { bounds.x = DETAIL_LEFT },
		)

	private fun editHud() = animateClose { ScreenController.show(HudEditorScreen(ModRegistry.findMods<HudMod>())) }

	private companion object {
		const val DETAIL_LEFT = CatalogRail.WIDTH + ModulePane.WIDTH
	}
}
