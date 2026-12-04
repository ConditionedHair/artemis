package com.github.conditioner.artemis.feature.legacyanimations

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.minecraft189.transform.ArmorAnimationTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.HandAnimationTransformer
import com.github.conditioner.artemis.platform.minecraft189.transform.HudAnimationTransformer
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/** Restores selected legacy first-person and armour animation effects. */
open class LegacyAnimationsMod :
    ConfigurableMod(createDefaultSettings(), createSettingsSections()), ModDescriptor {
    init {
        instance = this
        addTransformer(HandAnimationTransformer())
        addTransformer(ArmorAnimationTransformer())
        addTransformer(HudAnimationTransformer())
    }

    override val displayName: String = "Old Animations"

    override val id: String = "OldAnimations"

    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")

    companion object {
        @get:JvmStatic
        var instance: LegacyAnimationsMod? = null
            private set

        private fun createDefaultSettings(): HashMap<String, Any> =
            hashMapOf("oldblockhit" to 0, "redarmor" to 0, "test" to 1.0)

        private fun createSettingsSections(): List<SettingsSection> =
            listOf(
                SettingsGroup(
                    8.0,
                    BooleanSettingControl("Old Block Hitting / Eating", "oldblockhit"),
                    BooleanSettingControl("Red Armor on Damage", "redarmor"),
                )
            )
    }
}
