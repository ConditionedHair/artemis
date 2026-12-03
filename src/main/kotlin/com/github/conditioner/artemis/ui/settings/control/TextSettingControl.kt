package com.github.conditioner.artemis.ui.settings.control

import com.github.conditioner.artemis.mod.ConfigurableMod
import com.github.conditioner.artemis.ui.element.ElementGroup
import com.github.conditioner.artemis.ui.element.text.TextElement
import com.github.conditioner.artemis.ui.retained.Element
import com.github.conditioner.artemis.ui.retained.TextField
import java.awt.Color

/** Retained text editor; the legacy path is a read-only label. */
open class TextSettingControl(text: String, setting: String) : SettingControl(text, 15.0, setting) {
    private var value: Any? = ""

    protected open fun parse(text: String): Any? = text

    override fun createView(mod: ConfigurableMod, width: Double): Element {
        val key = settingKeys[0]
        val field =
            TextField(mod.settings[key].toString()) { next ->
                parse(next)?.let { mod.settings[key] = it }
            }
        field.onUpdate = {
            if (!field.focused) field.value = mod.settings[key].toString()
        }
        return settingRow(text, width, field)
    }

    override fun buildContent(
        group: ElementGroup,
        width: Double,
        mod: ConfigurableMod,
        firstLoad: Boolean,
    ) {
        super.buildContent(group)
        group.addChild(TextElement("text", "$text: $value", width / 26, 4.0, 1.0, 1.0, Color.WHITE))
    }

    override var values: Array<Any?>
        get() = arrayOf(value)
        set(values) {
            value = values[0]
        }
}

/** Invalid intermediate input is left editable without committing an invalid configuration. */
class IntegerSettingControl(text: String, setting: String, private val range: IntRange) :
    TextSettingControl(text, setting) {
    override fun parse(text: String): Any? = text.toIntOrNull()?.coerceIn(range)
}
