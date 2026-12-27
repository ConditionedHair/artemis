package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.ui.component.Component

abstract class SettingsContent(val text: String) {
	abstract fun createView(width: Double): Component<*>
}
