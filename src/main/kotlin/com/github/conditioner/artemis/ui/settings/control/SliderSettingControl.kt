package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.client.ArtemisClient
import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.control.HorizontalSlider
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.HollowRectangleElement
import com.github.conditioner.artemis.ui.element.RectangleElement
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.Slider
import java.awt.Color

open class SliderSettingControl(
    text: String,
    setting: String,
    private val min: Double,
    private val max: Double,
) : SettingControl(text, 15.0, setting) {
    private var value = 0.0
    private var restoreValue = false
    private lateinit var slider: HorizontalSlider

    override fun createView(mod: ConfigurableMod, width: Double): Element {
        val key = settingKeys[0]
        val slider = Slider(mod.settings.getDouble(key), min..max) { mod.settings[key] = it }
        slider.onUpdate = { slider.value = mod.settings.getDouble(key) }
        return settingRow(text, width, slider)
    }

    override fun buildContent(
        group: ElementGroup,
        width: Double,
        mod: ConfigurableMod,
        firstLoad: Boolean,
    ) {
        super.buildContent(group)
        val sliderX = width / 6.0 * 4.5
        slider = createSlider(sliderX)
        val valueText = value.toString()
        val valueX = sliderX - 5.0 - ArtemisClient.platform.font.getStringWidth(valueText)
        group.addChildren(
            slider,
            TextElement("text", text, width / 26.0, 4.0, 1.0, 1.0, Color(225, 225, 225)),
            TextElement("value", valueText, valueX, 4.0, 1.0, 1.0, Color(40, 40, 40)),
        )
        if (restoreValue) {
            slider.value = (value - min) / (max - min)
            restoreValue = false
        }
    }

    private fun createSlider(x: Double): HorizontalSlider =
        HorizontalSlider(
            "slide",
            x,
            4.0,
            1.0,
            1.0,
            Color(40, 40, 40),
            HollowRectangleElement("border", 0.0, 0.0, 50.0, 10.0, Color.WHITE),
            RectangleElement("slider", 0.0, 0.0, 1.0, 10.0, Color.WHITE),
        )

    override var values: Array<Any?>
        get() {
            value = slider.value * (max - min) + min
            return arrayOf(value)
        }
        set(values) {
            value = values[0] as Double
            restoreValue = true
        }
}
