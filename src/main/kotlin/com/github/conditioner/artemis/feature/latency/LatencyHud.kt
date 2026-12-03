package com.github.conditioner.artemis.feature.latency

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventHook
import com.github.conditioner.artemis.event.game.TickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class LatencyHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor {
    private var ping = 0

    init {
        ArtemisClient.events.addListener(this)
    }

    override fun buildContent(group: ElementGroup) {
        HudElements.addBackground(this, group)
        HudElements.addCenteredValue(this, group, ping.toString(), "ping", "Ping: ", " ms")
    }

    @EventHook
    open fun updatePing(event: TickEvent) {
        ping = if (NetworkLatencyAccess.clientPlayer != null) NetworkLatencyAccess.clientPing else 0
    }

    override val width: Double = 60.0

    override val height: Double = 15.0

    override val displayName: String = "Ping"

    override val id: String = "PingDisplay"

    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")

    companion object {
        private val defaultSettings = createDefaultSettings()
        private val defaultSettingsSections = createSettingsSections()

        private fun createDefaultSettings(): HashMap<String, Any> =
            hashMapOf(
                "mode" to 0,
                "backgroundcolor" to Color(0, 0, 0),
                "backgroundchroma" to false,
                "backgroundalpha" to 50,
                "tagcolor" to Color.WHITE,
                "tagchroma" to false,
                "tagalpha" to 255,
                "pingcolor" to Color.WHITE,
                "pingchroma" to false,
                "pingalpha" to 255,
            )

        private fun createSettingsSections(): ArrayList<SettingsSection> =
            arrayListOf(
                SettingsGroup(8.0, ChoiceSettingControl("Mode", 20.0, "mode", "Ping: 16", "16 ms")),
                SettingsGroup(
                    8.0,
                    ColorSettingControl(
                        "Background Color",
                        "backgroundcolor",
                        "backgroundalpha",
                        "backgroundchroma",
                    ),
                    ColorSettingControl("FPS Tag Color", "tagcolor", "tagalpha", "tagchroma"),
                    ColorSettingControl("FPS Color", "pingcolor", "pingalpha", "pingchroma"),
                ),
            )
    }
}
