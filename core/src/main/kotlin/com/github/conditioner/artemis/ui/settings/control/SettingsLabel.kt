package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color

open class SettingsLabel(text: String) : SettingsContent(text, 19.0) {
	override fun createView(mod: ConfigurableMod, width: Double): Element =
		Text(text).apply {
			scale = .75
			this.width = width / scale
			height = 18.0 / scale
			color = Theme.muted
		}

	override fun buildContent(
		group: ElementGroup,
		width: Double,
		mod: ConfigurableMod,
		firstLoad: Boolean,
	) {
		group.addChild(TextElement("text", text, 3.0, 1.0, 2.0, 2.0, Color.WHITE))
	}
}
