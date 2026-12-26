package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Toggle

class BooleanSettingControl(
	text: String,
	private val setting: Setting<Boolean>,
	supportedVersions: List<GameVersion> = GameVersion.supported,
) : SettingsContent(text, supportedVersions) {
	override fun createView(width: Double): Component<*> =
		settingRow(
			text,
			width,
			Toggle(setting.value).configure {
				onChange { setting.value = it }
				on<Updated> { checked = setting.value }
			},
		)
}
