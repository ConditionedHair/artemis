package com.github.conditioner.artemis.feature.keystrokes

import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class KeystrokesHud :
    HudMod(createDefaultSettings(), createSettingsSections()), ModDescriptor {
    private val fades = KeyBindingAccess.Keybind.values().associateWith { KeyFade() }

    override fun beginRender() {
        KeystrokesInput.registerEvents()
    }

    private fun layout(): List<KeystrokesLayout.Tile> =
        KeystrokesLayout.tiles(
            KeystrokesLayout.order(settings["roworder"] as String).filter {
                settings.getInt(it.name) == 1
            },
            settings.getDouble("keygap").coerceIn(0.0, 10.0),
            settings.getDouble("spaceheight").coerceIn(4.0, 24.0),
        )

    override fun buildContent(group: ElementGroup) {
        val now = System.nanoTime()
        val perTick = settings.getInt("pertick") == 1
        for (key in KeyBindingAccess.Keybind.values()) {
            val held = !showPreview && KeyBindingAccess.held(key, perTick)
            val pressed =
                if (key == KeyBindingAccess.Keybind.JUMP && settings.getInt("jumppulse") == 1)
                    KeystrokesInput.jumpShown(held, now)
                else held
            fades
                .getValue(key)
                .update(
                    pressed,
                    now,
                    settings.getDouble("bgfadein"),
                    settings.getDouble("bgfadeout"),
                    settings.getDouble("textfadein"),
                    settings.getDouble("textfadeout"),
                )
        }
        for (tile in layout()) KeystrokeTile(tile, fades.getValue(tile.key))
            .buildContent(this, group)
    }

    override val width: Double
        get() = layout().maxOfOrNull { it.x + it.width } ?: 0.0

    override val height: Double
        get() = layout().maxOfOrNull { it.y + it.height } ?: 0.0

    override val displayName = "Keystrokes"
    override val id = "KeystrokesDisplay"
    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")

    companion object {
        internal fun createDefaultSettings(): Map<String, Any> = buildMap {
            put("roworder", "MOVEMENT,SPACEBAR,MOUSE,SPRINT,SNEAK")
            for (row in KeystrokesLayout.Row.values()) put(
                row.name,
                if (row == KeystrokesLayout.Row.MOVEMENT) 1 else 0,
            )
            put("arrows", 0)
            put("cpsmode", 0)
            put("keygap", 3.0)
            put("keyradius", 0.0)
            put("spaceheight", 18.0)
            put("spacelinewidth", 41.0)
            put("spacelinethickness", 1.0)
            put("jumppulse", 0)
            put("pertick", 0)
            for (key in listOf("bgfadein", "bgfadeout", "textfadein", "textfadeout")) put(key, 0.0)
            for ((prefix, color, alpha) in
                listOf(
                    Triple("key", Color.WHITE, 255),
                    Triple("keypress", Color.WHITE, 255),
                    Triple("background", Color.BLACK, 50),
                    Triple("backgroundpress", Color.WHITE, 50),
                )) {
                put("${prefix}color", color)
                put("${prefix}chroma", false)
                put("${prefix}alpha", alpha)
            }
        }

        private fun createSettingsSections(): List<SettingsSection> =
            listOf(
                SettingsGroup(8.0, KeystrokesRowsControl()),
                SettingsGroup(
                    8.0,
                    BooleanSettingControl("Movement Arrows", "arrows"),
                    ChoiceSettingControl(
                        "Click Counter",
                        20.0,
                        "cpsmode",
                        "None",
                        "Small",
                        "Large",
                        "Only",
                    ),
                    BooleanSettingControl("Show Each Jump", "jumppulse"),
                    BooleanSettingControl("Per-Tick Updates", "pertick"),
                ),
                SettingsGroup(
                    8.0,
                    SliderSettingControl("Key Spacing", "keygap", 0.0, 10.0),
                    SliderSettingControl("Key Corner Radius", "keyradius", 0.0, 16.0),
                    SliderSettingControl("Spacebar Height", "spaceheight", 4.0, 24.0),
                    SliderSettingControl("Spacebar Line Width", "spacelinewidth", 1.0, 60.0),
                    SliderSettingControl("Spacebar Line Thickness", "spacelinethickness", 0.5, 6.0),
                ),
                SettingsGroup(
                    8.0,
                    ColorSettingControl("Unpressed Key Color", "keycolor", "keyalpha", "keychroma"),
                    ColorSettingControl(
                        "Pressed Key Color",
                        "keypresscolor",
                        "keypressalpha",
                        "keypresschroma",
                    ),
                    ColorSettingControl(
                        "Unpressed BG Color",
                        "backgroundcolor",
                        "backgroundalpha",
                        "backgroundchroma",
                    ),
                    ColorSettingControl(
                        "Pressed BG Color",
                        "backgroundpresscolor",
                        "backgroundpressalpha",
                        "backgroundpresschroma",
                    ),
                ),
                SettingsGroup(
                    8.0,
                    SliderSettingControl("Background Fade In (ms)", "bgfadein", 0.0, 250.0),
                    SliderSettingControl("Background Fade Out (ms)", "bgfadeout", 0.0, 250.0),
                    SliderSettingControl("Text Fade In (ms)", "textfadein", 0.0, 250.0),
                    SliderSettingControl("Text Fade Out (ms)", "textfadeout", 0.0, 250.0),
                ),
            )
    }
}
