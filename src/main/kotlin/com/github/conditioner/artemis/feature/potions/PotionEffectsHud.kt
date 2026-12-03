package com.github.conditioner.artemis.feature.potions

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.DrawableElement
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class PotionEffectsHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor {
    private var previewPotions: MutableList<Any?>? = null

    override fun beginRender() {
        previewPotions =
            mutableListOf(
                PotionEffectAccess.newPotion(3, 100, 0),
                PotionEffectAccess.newPotion(5, 15, 1),
                PotionEffectAccess.newPotion(9, 250, 1),
            )
    }

    override fun buildContent(group: ElementGroup) {
        HudElements.addBackground(this, group)
        var row = 0
        for (potion in renderPotions.toList()) addPotionRow(group, potion, row++)
    }

    private fun addPotionRow(group: ElementGroup, potion: Any?, row: Int) {
        group.addChildren(
            HudElements.text(
                settings,
                "name",
                PotionEffectAccess.getPotionNameAmplifier(potion),
                22.0,
                (row * 25 + 2).toDouble(),
                "name",
            ) as DrawableElement,
            HudElements.text(
                settings,
                "duration",
                PotionEffectAccess.getDurationString(potion)!!,
                22.0,
                (row * 25 + 13).toDouble(),
                "duration",
            ) as DrawableElement,
        )
        PotionEffectAccess.drawStatusIcon(group, potion, 2.0, (row * 25 + 2).toDouble())
    }

    private val renderPotions: List<Any?>
        get() {
            val potions =
                PotionEffectAccess.getActivePotionEffects(PotionEffectAccess.clientPlayer)!!
            return if (showPreview && potions.isEmpty()) previewPotions!!.toList() else potions
        }

    override val width: Double
        get() =
            renderPotions.toList().fold(0.0) { width, potion ->
                maxOf(
                    width,
                    27.0 +
                        ArtemisClient.platform.font.getStringWidth(
                            PotionEffectAccess.getPotionNameAmplifier(potion)
                        ),
                )
            }

    override val height: Double
        get() = (renderPotions.size * 25).toDouble()

    override val displayName: String = "Potions"

    override val id: String = "PotionDisplay"

    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")

    companion object {
        private val defaultSettings = createDefaultSettings()
        private val defaultSettingsSections = createSettingsSections()

        private fun createDefaultSettings(): HashMap<String, Any> =
            hashMapOf(
                "backgroundcolor" to Color(0, 0, 0),
                "backgroundchroma" to false,
                "backgroundalpha" to 50,
                "namecolor" to Color.WHITE,
                "namechroma" to false,
                "namealpha" to 255,
                "durationcolor" to Color.WHITE,
                "durationchroma" to false,
                "durationalpha" to 255,
            )

        private fun createSettingsSections(): ArrayList<SettingsSection> =
            arrayListOf(
                SettingsGroup(
                    8.0,
                    ColorSettingControl(
                        "Background Color",
                        "backgroundcolor",
                        "backgroundalpha",
                        "backgroundchroma",
                    ),
                    ColorSettingControl("Name Color", "namecolor", "namealpha", "namechroma"),
                    ColorSettingControl(
                        "Duration Color",
                        "durationcolor",
                        "durationalpha",
                        "durationchroma",
                    ),
                )
            )
    }
}
