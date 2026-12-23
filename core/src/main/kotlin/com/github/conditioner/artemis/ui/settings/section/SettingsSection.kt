package com.github.conditioner.artemis.ui.settings.section

import com.github.conditioner.artemis.ui.retained.Element

interface SettingsSection {
	fun createView(width: Double): Element
}
