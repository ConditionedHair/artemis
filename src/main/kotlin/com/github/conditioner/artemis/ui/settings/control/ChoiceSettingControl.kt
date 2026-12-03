package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.control.CycleButton
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.retained.Choice
import com.github.conditioner.artemis.ui.retained.Element
import java.awt.Color

open class ChoiceSettingControl(
    text: String,
    height: Double,
    setting: String,
    vararg modes: String,
) : SettingControl(text, height, setting) {
    private val modes = modes
    private lateinit var modeSelector: CycleButton

    override fun createView(mod: ConfigurableMod, width: Double): Element {
        val key = settingKeys[0]
        fun selected() = mod.settings.getInt(key).coerceIn(0, maxOf(0, modes.lastIndex))
        val choice =
            Choice(modes.indices.toList(), selected(), { modes.getOrNull(it) ?: "No choices" }) {
                mod.settings[key] = it
            }
        choice.enabled = modes.isNotEmpty()
        choice.onUpdate = { choice.value = selected() }
        return settingRow(text, width, choice)
    }

    override fun buildContent(
        group: ElementGroup,
        width: Double,
        mod: ConfigurableMod,
        firstLoad: Boolean,
    ) {
        super.buildContent(group)
        val fontHeight = ArtemisClient.platform.font.fontHeight
        modeSelector =
            CycleButton(
                "toggle",
                width / 6.0 * 4.0,
                height / 2.0 - (fontHeight + 3) / 2.0,
                1.0,
                1.0,
                Color.WHITE,
                modes.size,
            )
        group.addChildren(
            TextElement(
                "text",
                text,
                width / 26.0,
                height / 2.0 - fontHeight / 2.0,
                1.0,
                1.0,
                Color(225, 225, 225),
            ),
            modeSelector,
        )
        addModeLabels()
    }

    private fun addModeLabels() {
        for ((index, mode) in modes.withIndex()) {
            val textX = 30.0 - ArtemisClient.platform.font.getStringWidth(mode) / 2.0
            modeSelector.addChild(
                TextElement(index.toString(), mode, textX, 2.0, 1.0, 1.0, Color(225, 225, 225))
            )
        }
    }

    override var values: Array<Any?>
        get() = arrayOf(modeSelector.value)
        set(value) {
            modeSelector.value = value[0] as Int
        }
}
