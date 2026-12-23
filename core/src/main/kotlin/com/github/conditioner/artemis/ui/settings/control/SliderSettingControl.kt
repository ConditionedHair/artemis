package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Slider
import java.util.Locale

class SliderSettingControl(
	text: String,
	private val setting: Setting<Double>,
	private val min: Double,
	private val max: Double,
	supportedVersions: List<GameVersion> = GameVersion.supported,
) : SettingsContent(text, supportedVersions) {
	override fun createView(width: Double): Element {
		val slider = Slider(setting.value, min..max) { setting.value = it }
		if (max - min >= 10.0) slider.format = { "%.0f".format(Locale.ROOT, it) }
		slider.onUpdate = { slider.value = setting.value }
		return settingRow(text, width, slider)
	}
}
