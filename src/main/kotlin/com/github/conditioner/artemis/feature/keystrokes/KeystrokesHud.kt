package com.github.conditioner.artemis.feature.keystrokes

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.mod.HudMod
import com.github.conditioner.artemis.mod.ModDescriptor
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.settings.control.BooleanSettingControl
import com.github.conditioner.artemis.ui.settings.control.ChoiceSettingControl
import com.github.conditioner.artemis.ui.settings.control.ColorSettingControl
import com.github.conditioner.artemis.ui.settings.control.ConditionalSettingControl
import com.github.conditioner.artemis.ui.settings.control.SliderSettingControl
import com.github.conditioner.artemis.ui.settings.section.SettingsGroup
import com.github.conditioner.artemis.ui.settings.section.SettingsSection
import java.awt.Color

open class KeystrokesHud : HudMod(defaultSettings, defaultSettingsSections), ModDescriptor {
    private val modes = mutableMapOf<Int, Array<KeystrokeTile>>()

    override fun beginRender() {
        modes[0] = createLayout(false, false)
        modes[1] = createLayout(true, false)
        modes[2] = createLayout(true, true)
    }

    private fun createLayout(includeJump: Boolean, includeMouse: Boolean): Array<KeystrokeTile> {
        val keys = mutableListOf<KeystrokeTile>()
        keys.add(KeystrokeTile(KeyBindingAccess.Keybind.FORWARD, 21.0, 0.0, 18.0, 18.0))
        keys.add(KeystrokeTile(KeyBindingAccess.Keybind.LEFT, 0.0, 21.0, 18.0, 18.0))
        keys.add(KeystrokeTile(KeyBindingAccess.Keybind.BACK, 21.0, 21.0, 18.0, 18.0))
        keys.add(KeystrokeTile(KeyBindingAccess.Keybind.RIGHT, 42.0, 21.0, 18.0, 18.0))
        if (includeJump)
            keys.add(
                KeystrokeTile(
                    KeyBindingAccess.Keybind.JUMP,
                    0.0,
                    42.0,
                    60.0,
                    18.0,
                    centeredLabel("space", "-------", 60.0),
                )
            )
        if (includeMouse) {
            keys.add(
                KeystrokeTile(
                    InputCodes.MouseMapping.BUTTON_ZERO,
                    0.0,
                    63.0,
                    28.5,
                    18.0,
                    centeredLabel("mouse", "LMB", 28.5),
                )
            )
            keys.add(
                KeystrokeTile(
                    InputCodes.MouseMapping.BUTTON_ONE,
                    31.5,
                    63.0,
                    28.5,
                    18.0,
                    centeredLabel("mouse", "RMB", 28.5),
                )
            )
        }
        return keys.toTypedArray()
    }

    private fun centeredLabel(id: String, label: String, width: Double): TextElement {
        val x = width / 2.0 - ArtemisClient.platform.font.getStringWidth(label) / 2.0
        return TextElement(id, label, x, 5.5, 1.0, 1.0, Color.WHITE)
    }

    private val selectedKeys: Array<KeystrokeTile>
        get() = modes[settings.getInt("mode")]!!

    override fun buildContent(group: ElementGroup) {
        for (key in selectedKeys) key.buildContent(this, group)
    }

    override val width: Double
        get() = selectedKeys.fold(0.0) { width, key -> maxOf(width, key.x + key.width) }

    override val height: Double
        get() = selectedKeys.fold(0.0) { height, key -> maxOf(height, key.y + key.height) }

    override val displayName: String = "Keystrokes"

    override val id: String = "KeystrokesDisplay"

    override val supportedVersions: Array<String>
        get() = arrayOf("1.8.9")

    companion object {
        private val defaultSettings = createDefaultSettings()
        private val defaultSettingsSections = createSettingsSections()

        private fun createDefaultSettings(): HashMap<String, Any> =
            hashMapOf(
                "mode" to 0,
                "keycolor" to Color(255, 255, 255),
                "keychroma" to false,
                "keyalpha" to 255,
                "keypresscolor" to Color(255, 255, 255),
                "keypresschroma" to false,
                "keypressalpha" to 255,
                "backgroundcolor" to Color(0, 0, 0),
                "backgroundchroma" to false,
                "backgroundalpha" to 50,
                "backgroundpresscolor" to Color(255, 255, 255),
                "backgroundpresschroma" to false,
                "backgroundpressalpha" to 50,
                "fadebetween" to 0,
                "fadetimemillis" to 200.0,
            )

        private fun createSettingsSections(): ArrayList<SettingsSection> =
            arrayListOf(
                SettingsGroup(
                    8.0,
                    ChoiceSettingControl(
                        "Mode",
                        20.0,
                        "mode",
                        "WASD",
                        "WASD_JUMP",
                        "WASD_JUMP_MOUSE",
                    ),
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
                ),
                SettingsGroup(
                    8.0,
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
                    BooleanSettingControl("Keystrokes Fade", "fadebetween"),
                    ConditionalSettingControl(
                        SliderSettingControl(
                            "Fade Time (Milliseconds)",
                            "fadetimemillis",
                            0.0,
                            500.0,
                        ),
                        "fadebetween",
                        1,
                    ),
                ),
            )
    }
}
