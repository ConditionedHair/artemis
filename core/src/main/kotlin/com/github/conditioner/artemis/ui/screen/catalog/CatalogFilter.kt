package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModCategory
import com.github.conditioner.artemis.mod.resolvedCategory

internal data class CatalogFilter(val category: ModCategory? = null, val query: String = "") {
	fun matches(mod: ConfigurableMod): Boolean =
		(category == null || mod.resolvedCategory == category) && mod.displayName.contains(query, ignoreCase = true)
}
