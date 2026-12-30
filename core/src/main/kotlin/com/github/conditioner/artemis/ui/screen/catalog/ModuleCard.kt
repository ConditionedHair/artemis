package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Paragraph
import com.github.conditioner.artemis.ui.theme.Theme

internal class ModuleCard(mod: ConfigurableMod, cardWidth: Double, openSettings: () -> Unit) :
	ModuleTile(mod, cardWidth, HEIGHT, Theme.CARD_RADIUS, rise = 1.0, openSettings) {
	init {
		children(
			icon(8.0, 8.0, size = 18.0, glyph = 12.0),
			*controls(cardWidth - 6.5, middle = 17.0),
			Label(mod.displayName).configure {
				bounds = BoundingBox(8.0, 31.0, cardWidth - 16.0)
				style { fontSize = 0.85 }
			},
			Paragraph(mod.description, 2).configure {
				bounds = BoundingBox(8.0, 43.0, cardWidth - 16.0)
				style { fontSize = 0.66 }
			},
		)
	}

	private companion object {
		const val HEIGHT = 70.0
	}
}
