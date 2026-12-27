package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.ui.component.Component

interface SettingsSection {
	val isEmpty: Boolean
		get() = false

	fun createView(width: Double): Component<*>
}
