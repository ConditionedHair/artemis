package com.github.conditioner.artemis.mod

import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.util.Collections

/** A mod with independent settings and an ordered settings-screen layout. */
open class ConfigurableMod(defaults: Map<String, Any?>, settingsSections: List<SettingsSection>) :
    Mod() {
    open var settings = ModSettings(mapOf("enabled" to false) + defaults)

    /** Read-only ordered layout; individual controls retain their UI state. */
    open val settingsSections: List<SettingsSection> =
        Collections.unmodifiableList(settingsSections.toList())
}
