package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.ui.component.Component

interface SettingsSection {
	fun createView(width: Double): Component<*>
}
