package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.KeyField

class KeySettingControl(text: String, private val setting: Setting<KeyMapping>) : SettingsContent(text) {
	override fun createView(width: Double): Component<*> =
		settingRow(
			text,
			width,
			KeyField(setting.value).configure {
				onChange { setting.value = it }
				on<Updated> { value = setting.value }
			},
		)
}
