package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.layout.Justify
import com.github.conditioner.artemis.ui.theme.Theme
import com.github.conditioner.artemis.ui.theme.colorScheme

class SettingsHeading(private val text: String) : SettingsSection {
	override fun createView(width: Double): Component<*> =
		Block().configure {
			bounds = BoundingBox(width = width, height = 18.0)
			layout { justify = Justify.END }
			children(
				Label(text).configure {
					style {
						fontSize = Theme.SMALL_SIZE
						color = colorScheme.muted
					}
				}
			)
		}
}
