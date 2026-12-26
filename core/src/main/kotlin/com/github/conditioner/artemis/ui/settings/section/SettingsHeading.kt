package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.theme.colorScheme

class SettingsHeading(private val text: String) : SettingsSection {
	override fun createView(width: Double): Component<*> =
		Label(text.uppercase()).configure {
			bounds = BoundingBox(x = 4.0, width = width - 4.0, height = 16.0)
			style {
				fontSize = 0.7
				color = colorScheme.muted
			}
		}
}
