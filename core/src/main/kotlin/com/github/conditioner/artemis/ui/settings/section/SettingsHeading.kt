package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.retained.Theme

class SettingsHeading(private val text: String) : SettingsSection {
	override fun createView(width: Double): Element =
		Text(text.uppercase()).apply {
			scale = 0.7
			color = Theme.muted
			x = 4.0
			this.width = (width - 4.0) / scale
			height = 16.0 / scale
		}
}
