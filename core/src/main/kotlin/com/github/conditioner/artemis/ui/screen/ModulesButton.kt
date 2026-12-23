package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModRegistry

object ModulesButton {
	const val LABEL = "Artemis modules"

	fun open() = ScreenController.show(ModCatalogScreen(ModRegistry.findMods<ConfigurableMod>(), false))
}
