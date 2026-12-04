package com.github.conditioner.artemis.feature.fieldofview

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.minecraft189.transform.FieldOfViewTransformer
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ConditionalSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/** Configurable sprint field of view; setting keys remain stable for persistence. */
open class FieldOfViewMod :
    ConfigurableMod(createDefaultSettings(), createSettingsSections()), ModDescriptor {
    init {
        instance = this
        addTransformer(FieldOfViewTransformer())
    }

    override val displayName: String = "FOV Modifier"

    override val id: String = "FOVModifier"

    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")

    companion object {
        @get:JvmStatic
        var instance: FieldOfViewMod? = null
            private set

        private fun createDefaultSettings(): HashMap<String, Any> =
            hashMapOf("customizablefov" to 0, "sprintfov" to 1.1)

        private fun createSettingsSections(): List<SettingsSection> =
            listOf(
                SettingsGroup(
                    8.0,
                    BooleanSettingControl("Customizable FOV", "customizablefov"),
                    ConditionalSettingControl(
                        SliderSettingControl("Sprint FOV Change", "sprintfov", 0.5, 1.5),
                        "customizablefov",
                        1,
                    ),
                )
            )
    }
}
