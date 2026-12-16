package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.mod.settings.Setting
import com.github.conditioner.artemis.mod.settings.Settings
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/**
 * A mod with persisted [settings] and an ordered settings-screen layout.
 *
 * Declare each setting once, as a property, through [settings], before [settingsSections], which
 * refers to them.
 */
abstract class ConfigurableMod : Mod() {
	/** Declared settings and their live persisted values. */
	val settings = Settings { id }

	val enabled: Setting<Boolean> = settings.boolean("enabled", false)

	/** Read-only ordered layout; individual controls retain their UI state. */
	open val settingsSections: List<SettingsSection> = emptyList()
}
