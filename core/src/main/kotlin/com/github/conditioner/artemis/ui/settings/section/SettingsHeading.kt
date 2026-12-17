package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Text
import com.github.conditioner.artemis.ui.retained.Theme
import java.awt.Color

open class SettingsHeading(open val text: String) : SettingsSection(20.0) {
	override fun createView(mod: ConfigurableMod, width: Double): Element =
		Text(text.uppercase()).apply {
			scale = 0.7
			color = Theme.muted
			x = 4.0
			this.width = (width - 4.0) / scale
			height = 16.0 / scale
		}

	override fun buildContent(
		group: ElementGroup,
		width: Double,
		separation: Double,
		mod: ConfigurableMod,
		firstLoad: Boolean,
	) {
		val textX = width / 2.0 - ArtemisClient.platform.font.getStringWidth(text) * 1.5
		val textY = height / 2.0 - ArtemisClient.platform.font.fontHeight * 1.5
		group.addChild(TextElement("text", text, textX, textY, 3.0, 3.0, Color.WHITE))
	}
}
