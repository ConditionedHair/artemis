package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.retained.Theme

class SettingsLabel(text: String) : SettingsContent(text) {
	override fun createView(width: Double): Element =
		Text(text).apply {
			scale = .75
			this.width = width / scale
			height = 18.0 / scale
			color = Theme.muted
		}
}
