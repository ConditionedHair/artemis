package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.Palette
import com.github.conditioner.artemis.ui.control.ToggleSwitch
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.RoundedRectangleElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Toggle
import java.awt.Color

open class BooleanSettingControl(text: String, setting: String) :
    SettingControl(text, 15.0, setting) {
    private lateinit var toggle: ToggleSwitch

    override fun createView(mod: ConfigurableMod, width: Double): Element {
        val key = settingKeys[0]
        val toggle = Toggle(mod.settings.checked(key)) { mod.settings.setChecked(key, it) }
        toggle.onUpdate = { toggle.checked = mod.settings.checked(key) }
        return settingRow(text, width, toggle)
    }

    override fun buildContent(
        group: ElementGroup,
        width: Double,
        mod: ConfigurableMod,
        firstLoad: Boolean,
    ) {
        super.buildContent(group)
        val rowY = height / 2.0 - ArtemisClient.platform.font.fontHeight / 2.0
        toggle = createToggle(width / 6.0 * 5.0, rowY)
        group.addChildren(
            TextElement("text", text, width / 26.0, rowY, 1.0, 1.0, Color(225, 225, 225)),
            toggle,
        )
    }

    private fun createToggle(x: Double, y: Double): ToggleSwitch =
        ToggleSwitch(
            "toggle",
            x,
            y,
            1.0,
            1.0,
            Color.WHITE,
            1,
            21,
            RoundedRectangleElement("0", 0.0, 0.0, 30.0, 10.0, 5.0, Color(125, 0, 0)),
            RoundedRectangleElement("1", 0.0, 0.0, 30.0, 10.0, 5.0, Color(0, 125, 0)),
            RoundedRectangleElement("slide", 0.0, 1.0, 8.0, 8.0, 4.0, Palette.MAIN),
        )

    override var values: Array<Any?>
        get() = arrayOf(toggle.value)
        set(value) {
            toggle.value = value[0] as Int
        }
}
