package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.client.ClientPreferences
import com.github.conditioner.artemis.ui.render.GlyphShape

internal enum class CatalogDensity(val glyph: GlyphShape) {
	COMFORTABLE(GlyphShape.GRID),
	COMPACT(GlyphShape.ROWS);

	companion object {
		var current: CatalogDensity
			get() = if (ClientPreferences.compactCatalog.value) COMPACT else COMFORTABLE
			set(density) = ClientPreferences.setCompactCatalog(density == COMPACT)
	}
}
