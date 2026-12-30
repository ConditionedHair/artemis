package com.github.conditioner.artemis.ui.screen.catalog

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.motion.Motion
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

internal class ModuleRow(mod: ConfigurableMod, rowWidth: Double, openSettings: () -> Unit) :
	ModuleTile(mod, rowWidth, HEIGHT, Theme.CONTROL_RADIUS, rise = 0.0, openSettings) {
	init {
		children(
			icon(3.0, 3.0, size = 15.0, glyph = 10.0),
			Label(mod.displayName).configure {
				bounds = BoundingBox(24.0, 5.7, rowWidth - 24.0 - 48.0)
				style { fontSize = 0.8 }
				on<Updated> { style { color = Motion.mix(colorScheme.muted, colorScheme.text, strength) } }
			},
			*controls(rowWidth - 3.5, middle = HEIGHT / 2),
		)
	}

	private companion object {
		const val HEIGHT = 21.0
	}
}
