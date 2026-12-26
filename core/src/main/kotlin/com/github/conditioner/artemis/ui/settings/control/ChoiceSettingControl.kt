package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.settings.ChoiceSetting
import com.github.conditioner.artemis.platform.GameVersion
import com.github.conditioner.artemis.ui.callback.Updated
import com.github.conditioner.artemis.ui.component.Component
import com.github.conditioner.artemis.ui.component.configure
import com.github.conditioner.artemis.ui.component.impl.Choice
import com.github.conditioner.artemis.ui.component.impl.Segmented
import com.github.conditioner.artemis.ui.screen.ScreenController

class ChoiceSettingControl(
	text: String,
	private val setting: ChoiceSetting<*>,
	supportedVersions: List<GameVersion> = GameVersion.supported,
) : SettingsContent(text, supportedVersions) {
	private val modes: List<String> = setting.labels()

	override fun createView(width: Double): Component<*> = settingRow(text, width, segmented(width) ?: choice())

	private fun segmented(width: Double): Component<*>? {
		if (modes.size !in 2..4) return null
		return Segmented(modes.indices.toList(), setting.index) { modes[it] }
			.configure {
				onChange { setting.index = it }
				on<Updated> { if (value != setting.index) value = setting.index }
			}
			.takeIf { it.fits(ScreenController.renderer, width * 0.58) }
	}

	private fun choice(): Component<*> =
		Choice(modes.indices.toList(), setting.index) { modes.getOrNull(it) ?: "No choices" }.configure {
			enabled = modes.isNotEmpty()
			onChange { setting.index = it }
			on<Updated> { value = setting.index }
		}
}
