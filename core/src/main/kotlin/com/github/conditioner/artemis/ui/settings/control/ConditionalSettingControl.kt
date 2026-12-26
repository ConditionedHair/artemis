package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Block

class ConditionalSettingControl(
	private val control: SettingsContent,
	private val shownWhen: () -> Boolean,
) : SettingsContent(control.text, control.supportedVersions) {
	override fun createView(width: Double): Component<*> =
		Block().configure {
			bounds.width = width
			visible = shownWhen()
			on<Updated> { visible = shownWhen() }
			children(control.createView(width))
		}
}
