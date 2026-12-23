package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.retained.Element

abstract class SettingsContent(
	val text: String,
	val supportedVersions: List<GameVersion> = GameVersion.supported,
) {
	abstract fun createView(width: Double): Element
}
