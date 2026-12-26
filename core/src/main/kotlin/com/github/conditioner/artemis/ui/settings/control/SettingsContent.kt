package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.component.Component

abstract class SettingsContent(
	val text: String,
	val supportedVersions: List<GameVersion> = GameVersion.supported,
) {
	abstract fun createView(width: Double): Component<*>
}
