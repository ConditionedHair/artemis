package com.github.conditioner.artemis.ui.screen

import com.github.conditioner.artemis.input.InputCodes.KeyMapping
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModRegistry
import com.github.conditioner.artemis.mod.settings.ModSettingsStore
import com.github.conditioner.artemis.ui.retained.Column
import com.github.conditioner.artemis.ui.settings.control.SettingControl
import com.github.conditioner.artemis.ui.settings.retainedView
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/** Settings views are created once; built-in controls write settings directly on change. */
open class ModSettingsScreen(
    private val mod: ConfigurableMod,
    skipAnimation: Boolean,
    private val onBack: (() -> Unit)? = null,
) : MenuScreen(skipAnimation) {
    override val subtitle = "Module settings"
    override val closeLabel: String
        get() = if (onBack != null) "< Back" else "Close"

    override fun closeMenu() {
        super.closeMenu()
        onBack?.invoke()
    }

    override fun keyTyped(
        key: KeyMapping?,
        character: Char,
        repeatEvent: Boolean,
    ) {
        if (!scene.keyTyped(key, character, repeatEvent) && key == KeyMapping.KEY_ESCAPE)
            closeMenu()
    }

    private val sections = mod.settingsSections.toList()
    // Only legacy external sections use first-load array synchronisation.
    private var firstLoad = true

    override val title: String
        get() = ModRegistry.findRegistration(mod)?.displayName ?: mod.javaClass.simpleName

    override fun buildMenu() {
        val column =
            content.add(
                Column().apply {
                    width = content.width
                    gap = SEPARATION
                }
            )
        for (section in sections) {
            val view = section.retainedView(mod, content.width)
            if (view is LegacySectionView) {
                view.synchronise = { synchroniseControls(section) }
            }
            column.add(view)
        }
    }

    override fun afterRender() {
        firstLoad = false
    }

    /** The old ordered-value contract is isolated to external declarations using the bridge. */
    private fun synchroniseControls(section: SettingsSection) {
        if (section !is SettingsGroup) return
        for (row in section.controls) {
            if (row !is SettingControl) continue
            val keys = row.settingKeys
            if (firstLoad) {
                row.values = keys.map { mod.settings[it] }.toTypedArray()
            } else {
                val values = row.values
                keys.forEachIndexed { index, key -> mod.settings[key] = values[index] }
            }
        }
    }

    override fun exit() {
        ModRegistry.findRegistration(mod)?.let(ModSettingsStore::saveSettings)
    }

    companion object {
        const val SEPARATION = 6.0
    }
}
