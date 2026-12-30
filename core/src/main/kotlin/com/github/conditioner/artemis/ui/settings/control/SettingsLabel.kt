package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block
import com.github.conditioner.artemis.ui.component.impl.Paragraph
import com.github.conditioner.artemis.ui.style.Padding
import com.github.conditioner.artemis.ui.theme.Theme

class SettingsLabel(text: String) : SettingsContent(text) {
	override fun createView(width: Double): Component<*> =
		Block().configure {
			bounds.width = width
			style { padding = Padding(top = 7.0, bottom = 3.0) }
			children(
				Paragraph(text, 3).configure {
					bounds.width = width
					style { fontSize = Theme.SMALL_SIZE }
				}
			)
		}
}
