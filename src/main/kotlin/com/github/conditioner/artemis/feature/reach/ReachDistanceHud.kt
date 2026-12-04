package com.github.conditioner.artemis.feature.reach

import com.github.conditioner.artemis.event.EventManager
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.platform.minecraft189.transform.AttackDistanceTransformer
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import com.github.conditioner.artemis.util.Maths
import java.awt.Color

open class ReachDistanceHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor {
    private var reach = 0.0

    init {
        addTransformer(AttackDistanceTransformer())
        EventManager.register(this, this::onPlayerAttack)
    }

    override fun buildContent(group: ElementGroup) {
        HudElements.addBackground(this, group)
        HudElements.addCenteredValue(this, group, reach.toString(), "reach", "Reach: ", " blocks")
    }

    override val width: Double = 60.0

    override val height: Double = 15.0

    open fun onPlayerAttack(event: PlayerAttackEvent) {
        if (event.attacker!!.equals(TargetDistanceAccess.clientPlayer)) {
            val playerEyes =
                TargetDistanceAccess.getEntityPositionEyes(TargetDistanceAccess.clientPlayer)
            reach =
                Maths.round(
                    TargetDistanceAccess.getDistance(TargetDistanceAccess.lookAt, playerEyes) *
                        100.0
                ) / 100.0
        }
    }

    override val displayName: String = "Reach Display"

    override val id: String = "ReachDisplay"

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
                "reachcolor" to Color.WHITE,
                "reachchroma" to false,
                "reachalpha" to 255,
            )

        private fun createSettingsSections(): ArrayList<SettingsSection> =
            arrayListOf(
                SettingsGroup(8.0, ChoiceSettingControl("Mode", 20.0, "mode", "FPS: 60", "60 FPS")),
                SettingsGroup(
                    8.0,
                    ColorSettingControl(
                        "Background Color",
                        "backgroundcolor",
                        "backgroundalpha",
                        "backgroundchroma",
                    ),
                    ColorSettingControl("Reach Tag Color", "tagcolor", "tagalpha", "tagchroma"),
                    ColorSettingControl("Reach Color", "reachcolor", "reachalpha", "reachchroma"),
                ),
            )
    }
}
