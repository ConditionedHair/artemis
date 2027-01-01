package com.github.conditioner.artemis.ui.settings

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.ComponentWithChildren
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.component.impl.Scroll
import com.github.conditioner.artemis.ui.layout.Direction
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

internal fun moduleSettings(
	mod: ConfigurableMod,
	width: Double,
	gutter: Double,
	arrive: (row: Component<*>, index: Int) -> Unit,
): Scroll =
	Scroll(gutter).configure {
		bounds.width = width
		children(
			Block().configure {
				bounds.width = width
				layout { direction = Direction.VERTICAL }
				val sections = mod.settings.sections
				if (sections.isEmpty()) arrive(child(nothingToSet(width)), 0)
				sections
					.flatMap { section ->
						val view = child(section.createView(width))
						if (section is SettingsGroup && view is ComponentWithChildren<*>) view.children else listOf(view)
					}
					.forEachIndexed { index, row -> arrive(row, index) }
			}
		)
	}

private fun nothingToSet(width: Double) =
	Label("Nothing to adjust. Turn it on and it works.").configure {
		bounds.width = width
		style {
			fontSize = Theme.SMALL_SIZE
			color = colorScheme.muted
		}
	}
