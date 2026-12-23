package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.ui.retained.Box
import com.github.conditioner.artemis.ui.retained.Element

class ConditionalSettingControl(
	private val control: SettingsContent,
	private val shownWhen: () -> Boolean,
) : SettingsContent(control.text, control.supportedVersions) {
	override fun createView(width: Double): Element =
		Box().apply {
			this.width = width
			add(control.createView(width))
			visible = shownWhen()
			onUpdate = { visible = shownWhen() }
		}
}
