package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Slider
import java.util.Locale

class SliderSettingControl(
	text: String,
	private val setting: Setting<Double>,
	private val min: Double,
	private val max: Double,
	supportedVersions: List<GameVersion> = GameVersion.supported,
) : SettingsContent(text, supportedVersions) {
	override fun createView(width: Double): Component<*> =
		settingRow(
			text,
			width,
			Slider(setting.value, min..max).configure {
				if (max - min >= 10.0) format = { "%.0f".format(Locale.ROOT, it) }
				onChange { setting.value = it }
				on<Updated> { value = setting.value }
			},
		)
}
