package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.mod.settings.Settings
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

abstract class ConfigurableMod : Mod() {
	val settings = Settings { id }

	val enabled: Setting<Boolean> = settings.boolean("enabled", false)

	open val settingsSections: List<SettingsSection> = emptyList()
}
