package com.github.conditioner.artemis.feature.coordinates

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.event.EventHook
import com.github.conditioner.artemis.event.game.TickEvent
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.MultiTextElement
import com.github.conditioner.artemis.ui.hud.HudElements
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class CoordinatesHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor {
    private var x = 0.0
    private var y = 0.0
    private var z = 0.0

    init {
        ArtemisClient.events.addListener(this)
    }

    override fun buildContent(group: ElementGroup) {
        val coordinates = ElementGroup("text", 0.0, 0.0, 1.0, 1.0, Color.WHITE)
        coordinates.addChildren(
            coordinateRow("X: ", x, 3.0),
            coordinateRow("Y: ", y, 13.0),
            coordinateRow("Z: ", z, 23.0),
        )
        HudElements.addBackground(this, group)
        group.addChild(coordinates)
    }

    private fun coordinateRow(label: String, coordinate: Double, rowY: Double): MultiTextElement {
        // Preserve the original narrowing through double, including extreme-coordinate behaviour.
        val value = Math.round(coordinate).toDouble().toInt().toString()
        return MultiTextElement(
            "text",
            3.0,
            rowY,
            1.0,
            1.0,
            Color.WHITE,
            HudElements.text(settings, "tag", label, 0.0, 0.0, "tag"),
            HudElements.text(settings, "gps", value, 0.0, 0.0, "gps"),
        )
    }

    override val width: Double = 60.0

    override val height: Double = 35.0

    @EventHook
    open fun updateCoords(event: TickEvent) {
        val player = PlayerPositionAccess.clientPlayer
        if (player != null) {
            x = PlayerPositionAccess.getEntityX(player)
            y = PlayerPositionAccess.getEntityY(player)
            z = PlayerPositionAccess.getEntityZ(player)
        }
    }

    override val displayName: String = "GPS"

    override val id: String = "GPSDisplay"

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
                "tagcolor" to Color.WHITE,
                "tagchroma" to false,
                "tagalpha" to 255,
                "gpscolor" to Color.WHITE,
                "gpschroma" to false,
                "gpsalpha" to 255,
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
                    ColorSettingControl("GPS Tag Color", "tagcolor", "tagalpha", "tagchroma"),
                    ColorSettingControl("GPS Color", "gpscolor", "gpsalpha", "gpschroma"),
                )
            )
    }
}
