package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.settings.ChoiceSetting
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.retained.Choice
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Segmented
import com.github.conditioner.artemis.ui.screen.ScreenController

class ChoiceSettingControl(
	text: String,
	private val setting: ChoiceSetting<*>,
	supportedVersions: List<GameVersion> = GameVersion.supported,
) : SettingsContent(text, supportedVersions) {
	private val modes: List<String> = setting.labels()

	override fun createView(width: Double): Element {
		if (modes.size in 2..4) {
			val segmented =
				Segmented(modes.indices.toList(), setting.index, { modes[it] }) { setting.index = it }
			if (segmented.fits(ScreenController.renderer, width * 0.58)) {
				segmented.onUpdate = { if (segmented.value != setting.index) segmented.value = setting.index }
				return settingRow(text, width, segmented)
			}
		}
		val choice =
			Choice(modes.indices.toList(), setting.index, { modes.getOrNull(it) ?: "No choices" }) {
				setting.index = it
			}
		choice.enabled = modes.isNotEmpty()
		choice.onUpdate = { choice.value = setting.index }
		return settingRow(text, width, choice)
	}
}
