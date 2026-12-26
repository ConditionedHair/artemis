package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.ui.component.BoundingBox
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Label
import com.github.conditioner.artemis.ui.theme.colorScheme

class SettingsLabel(text: String) : SettingsContent(text) {
	override fun createView(width: Double): Component<*> =
		Label(text).configure {
			bounds = BoundingBox(width = width, height = 18.0)
			style {
				fontSize = 0.75
				color = colorScheme.muted
			}
		}
}
