package com.github.conditioner.artemis.feature.chat

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.minecraft189.transform.ChatRendererTransformer
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection

/** Optional chat background and text-shadow rendering reductions. */
open class ChatOptimizationsMod :
    ConfigurableMod(createDefaultSettings(), createSettingsSections()), ModDescriptor {
    init {
        instance = this
        addTransformer(ChatRendererTransformer())
    }

    override val displayName: String = "Optimizations"

    override val id: String = "Optimizations"

    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")

    companion object {
        @get:JvmStatic
        var instance: ChatOptimizationsMod? = null
            private set

        private fun createDefaultSettings(): HashMap<String, Any> =
            hashMapOf("chatbackground" to 1, "textshadow" to 1)

        private fun createSettingsSections(): List<SettingsSection> =
            listOf(
                SettingsGroup(
                    8.0,
                    BooleanSettingControl("Chat Background", "chatbackground"),
                    BooleanSettingControl("Chat Text Shadow", "textshadow"),
                )
            )
    }
}
