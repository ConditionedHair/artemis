package com.github.conditioner.artemis.feature.clickrate

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventHook
import com.github.conditioner.artemis.event.game.TickEvent
import com.github.conditioner.artemis.event.input.mouse.MouseClickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class ClickRateHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor {
    private val clicks = mutableListOf<Long>()
    private var cps = 0

    init {
        ArtemisClient.events.addListener(this)
    }

    override fun buildContent(group: ElementGroup) {
        HudElements.addBackground(this, group)
        HudElements.addCenteredValue(this, group, cps.toString(), "cps", "CPS: ", " CPS")
    }

    override val width: Double = 60.0

    override val height: Double = 15.0

    @EventHook
    open fun updateCPS(event: TickEvent) {
        clicks.removeIf { clickTime -> System.currentTimeMillis() - clickTime > 2000L }
        cps = clicks.size / 2
    }

    @EventHook
    open fun onClick(event: MouseClickEvent) {
        clicks.add(System.currentTimeMillis())
    }

    override val displayName: String = "CPS"

    override val id: String = "CPSDisplay"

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
                "cpscolor" to Color.WHITE,
                "cpschroma" to false,
                "cpsalpha" to 255,
            )

        private fun createSettingsSections(): ArrayList<SettingsSection> =
            arrayListOf(
                SettingsGroup(8.0, ChoiceSettingControl("Mode", 20.0, "mode", "CPS: 6", "6 CPS")),
                SettingsGroup(
                    8.0,
                    ColorSettingControl(
                        "Background Color",
                        "backgroundcolor",
                        "backgroundalpha",
                        "backgroundchroma",
                    ),
                    ColorSettingControl("CPS Tag Color", "tagcolor", "tagalpha", "tagchroma"),
                    ColorSettingControl("CPS Color", "cpscolor", "cpsalpha", "cpschroma"),
                ),
            )
    }
}
