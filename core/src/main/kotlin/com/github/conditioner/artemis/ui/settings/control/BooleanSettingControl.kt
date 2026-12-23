package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Toggle

class BooleanSettingControl(
	text: String,
	private val setting: Setting<Boolean>,
	supportedVersions: List<GameVersion> = GameVersion.supported,
) : SettingsContent(text, supportedVersions) {
	override fun createView(width: Double): Element {
		val toggle = Toggle(setting.value) { setting.value = it }
		toggle.onUpdate = { toggle.checked = setting.value }
		return settingRow(text, width, toggle)
	}
}
