package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.input.InputCodes
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.Palette
import com.github.conditioner.artemis.ui.control.KeyBindingField
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.HollowRectangleElement
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.KeyField
import java.awt.Color

open class KeyBindingSettingControl(text: String, height: Double, setting: String) :
    SettingControl(text, height, setting) {
    private var restoreKey = false
    private var key: InputCodes.InputMapping? = null
    private lateinit var keySelector: KeyBindingField

    override fun createView(mod: ConfigurableMod, width: Double): Element {
        val setting = settingKeys[0]
        val field =
            KeyField(mod.settings[setting] as InputCodes.InputMapping?) {
                mod.settings[setting] = it
            }
        field.onUpdate = { field.value = mod.settings[setting] as InputCodes.InputMapping? }
        return settingRow(text, width, field)
    }

    override fun buildContent(
        group: ElementGroup,
        width: Double,
        mod: ConfigurableMod,
        firstLoad: Boolean,
    ) {
        super.buildContent(group)
        keySelector = createKeySelector(width - 85.0)
        group.addChild(keySelector)
        if (restoreKey) {
            keySelector.value = key
            restoreKey = false
        }
    }

    private fun createKeySelector(x: Double): KeyBindingField =
        KeyBindingField(
            "keyselect",
            x,
            2.0,
            1.0,
            1.0,
            Color.WHITE,
            RectangleElement("bg", 0.0, 0.0, 80.0, 20.0, Palette.BACKGROUND),
            HollowRectangleElement("bg", 0.0, 0.0, 80.0, 20.0, 0.5, Palette.MAIN),
            TextElement("keyinput", "", 0.0, 5.0, 1.0, 1.0, Palette.MAIN),
        )

    override var values: Array<Any?>
        get() {
            key = keySelector.value
            return arrayOf(key)
        }
        set(value) {
            key = value[0] as InputCodes.InputMapping?
            restoreKey = true
        }
}
